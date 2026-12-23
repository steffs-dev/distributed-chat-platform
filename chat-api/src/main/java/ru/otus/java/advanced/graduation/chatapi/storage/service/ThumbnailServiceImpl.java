package ru.otus.java.advanced.graduation.chatapi.storage.service;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.otus.java.advanced.graduation.chatapi.config.properties.AttachmentsProperties;
import ru.otus.java.advanced.graduation.chatapi.storage.api.ThumbnailService;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.Iterator;

/**
 * Реализация {@link ThumbnailService} на Java ImageIO.
 *
 * <p>Исходное изображение декодируется потоково с предварительной
 * субдискретизацией ({@code setSourceSubsampling}), чтобы не держать
 * в памяти полноразмерный оригинал при построении маленького превью;
 * масштабирование выполняется билинейной интерполяцией, прозрачный фон
 * заливается белым, чтобы прозрачность PNG/GIF не превращалась в чёрную.
 * Ошибки чтения и декодирования перехватываются, логируются и приводят
 * к возврату {@code null} вместо исключения.
 */
@Slf4j
@Service
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ThumbnailServiceImpl implements ThumbnailService {

    TextTemplate textTemplate;
    AttachmentsProperties props;

    /**
     * Строит превью в пределах настроенных {@link AttachmentsProperties#thumbWidth()}
     * и {@link AttachmentsProperties#thumbHeight()} с сохранением пропорций.
     *
     * @param source путь к файлу исходного изображения
     * @return уменьшенное превью или {@code null}, если изображение не удалось
     * прочитать или декодировать
     * @throws IllegalArgumentException если настроенный размер превью не положителен
     */
    public BufferedImage render(Path source) {
        return resize(source, props.thumbWidth(), props.thumbHeight(), false);
    }

    /**
     * Строит квадратное превью: обрезает исходное изображение по центру
     * до квадрата и масштабирует его к стороне {@code size}.
     *
     * @param source путь к файлу исходного изображения
     * @param size   сторона квадратного превью в пикселях
     * @return квадратное превью {@code size}×{@code size} или {@code null},
     * если изображение не удалось прочитать или декодировать
     * @throws IllegalArgumentException если {@code size} не положителен
     */
    public BufferedImage renderSquare(Path source, int size) {
        return resize(source, size, size, true);
    }

    /**
     * Декодирует изображение по пути с субдискретизацией и масштабирует его
     * к целевому размеру.
     *
     * <p>При {@code square} из декодированного изображения вырезается центральный
     * квадрат и растягивается точно до {@code targetWidth}×{@code targetHeight};
     * иначе пропорции сохраняются (коэффициент не больше единицы — увеличение
     * не выполняется), и фактический размер может быть меньше целевого.
     * Любая ошибка чтения или декодирования (нет потока, нет декодера,
     * исключение ImageIO) логируется и приводит к {@code null}.
     *
     * @param source       путь к файлу исходного изображения
     * @param targetWidth  целевая ширина превью в пикселях
     * @param targetHeight целевая высота превью в пикселях
     * @param square       {@code true} — центральная обрезка до квадрата и точный
     *                     целевой размер, {@code false} — сохранение пропорций
     * @return превью или {@code null}, если изображение не удалось прочитать
     * или декодировать
     * @throws IllegalArgumentException если {@code targetWidth} или {@code targetHeight}
     *                                  не положительны
     */
    private BufferedImage resize(Path source, int targetWidth, int targetHeight, boolean square) {
        if (targetWidth <= 0 || targetHeight <= 0) {
            throw new IllegalArgumentException("Размеры превью должны быть положительными");
        }
        try (ImageInputStream in = ImageIO.createImageInputStream(source.toFile())) {
            if (in == null) return null;
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                log.info(textTemplate.getClassifiedText(
                        getClass(), "file.no-decoder", TextTemplate.LogType.INFO,
                        source.getFileName()));
                return null;
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                int w0 = reader.getWidth(0);
                int h0 = reader.getHeight(0);
                int step = square
                        ? Math.max(1, Math.min(w0, h0) / (targetWidth * 2))
                        : Math.max(1, Math.max(w0 / (targetWidth * 2), h0 / (targetHeight * 2)));

                ImageReadParam param = reader.getDefaultReadParam();
                param.setSourceSubsampling(step, step, 0, 0);
                BufferedImage src = reader.read(0, param);
                int sx = 0, sy = 0, sw = src.getWidth(), sh = src.getHeight();
                int dw, dh;
                if (square) {
                    int side = Math.min(sw, sh);
                    sx = (sw - side) / 2;
                    sy = (sh - side) / 2;
                    sw = side;
                    sh = side;
                    dw = targetWidth;
                    dh = targetHeight;
                } else {
                    double k = Math.min(1.0, Math.min((double) targetWidth / sw, (double) targetHeight / sh));
                    dw = Math.max(1, (int) Math.round(sw * k));
                    dh = Math.max(1, (int) Math.round(sh * k));
                }

                BufferedImage dst = new BufferedImage(dw, dh, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = dst.createGraphics();
                try {
                    g.setColor(Color.WHITE);   // прозрачность PNG/GIF не должна стать чёрной
                    g.fillRect(0, 0, dw, dh);
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                            RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    g.setRenderingHint(RenderingHints.KEY_RENDERING,
                            RenderingHints.VALUE_RENDER_QUALITY);
                    g.drawImage(src, 0, 0, dw, dh, sx, sy, sx + sw, sy + sh, null);
                } finally {
                    g.dispose();
                }
                return dst;
            } finally {
                reader.dispose();
            }
        } catch (Exception e) {
            log.warn(textTemplate.getClassifiedText(
                    getClass(), "file.failed.build.preview", TextTemplate.LogType.WARN,
                    source.getFileName(), e.getMessage()));
            return null;
        }
    }
}

