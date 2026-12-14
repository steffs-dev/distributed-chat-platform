package ru.otus.java.advanced.graduation.chatapi.user.service;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import ru.otus.java.advanced.graduation.chatapi.config.properties.AttachmentsProperties;
import ru.otus.java.advanced.graduation.chatapi.config.properties.ValidationProperties;
import ru.otus.java.advanced.graduation.chatapi.storage.api.FileStorage;
import ru.otus.java.advanced.graduation.chatapi.storage.api.ThumbnailService;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserService;
import ru.otus.java.advanced.graduation.chatapi.user.model.User;
import ru.otus.java.advanced.graduation.chatapi.user.repository.UserRepository;
import ru.otus.java.advanced.graduation.chatapi.user.dto.UserSummaryDtoResp;
import ru.otus.java.advanced.graduation.chatcommon.dto.AuthRequest;
import ru.otus.java.advanced.graduation.chatcommon.dto.AuthResponse;
import ru.otus.java.advanced.graduation.chatcommon.enums.AuthRoles;
import ru.otus.java.advanced.graduation.chatcommon.event.UserRegistrationEvent;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.AccessDeniedException;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.UnauthorizedException;
import ru.otus.java.advanced.graduation.chatcommon.security.JwtUtil;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Реализация {@link UserService}.
 * <p>
 * Обеспечивает регистрацию, аутентификацию, управление профилем, аватарками,
 * администрирование и поиск пользователей. Использует {@link UserRepository}
 * для доступа к данным, {@link FileStorage} и {@link ThumbnailService} для работы
 * с аватарками, {@link JwtUtil} для генерации токенов.
 */
@Service
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UserServiceImpl implements UserService {

    UserRepository userRepository;
    PasswordEncoder passwordEncoder;
    JwtUtil jwtUtil;
    ApplicationEventPublisher publisher;
    FileStorage fileStorage;
    ThumbnailService thumbnailService;
    TransactionTemplate transactionTemplate;
    TextTemplate textTemplate;
    ValidationProperties validation;
    AttachmentsProperties attachments;

    @Override
    public Optional<User> findById(String id) {
        return userRepository.findById(id);
    }

    @Override
    public Optional<User> findByLogin(String login) {
        return userRepository.findByLogin(login);
    }

    @Override
    public User save(AuthRequest request) {
        String login = request.login() == null ? "" : request.login().trim();
        String password = request.password() == null ? "" : request.password();

        if (login.length() < validation.loginMin() || login.length() > validation.loginMax()) {
            throw new IllegalArgumentException(textTemplate.format("exception.login.length",
                    validation.loginMin(), validation.loginMax()));
        }
        if (password.length() < validation.passwordMin()) {
            throw new IllegalArgumentException(textTemplate.format("exception.password.length",
                    validation.passwordMin()));
        }
        String userId = UUID.randomUUID().toString();

        User newUser = User.builder()
                .id(userId)
                .login(login)
                .nickname(login)
                .passwordHash(passwordEncoder.encode(request.password()))
                .role(AuthRoles.USER.getDescription())
                .isActive(true)
                .createdAt(LocalDateTime.now())
                .kickedAt(null)
                .avatarPath(null)
                .avatarUpdatedAt(null)
                .build();

        userRepository.insertUser(newUser);

        publisher.publishEvent(
                new UserRegistrationEvent(
                        newUser.getId(), newUser.getLogin(), newUser.getCreatedAt()));

        return newUser;
    }

    @Override
    @Transactional
    public AuthResponse register(AuthRequest request) {
        User newUser = save(request);
        return createAuthResponse(newUser);
    }

    @Override
    public AuthResponse login(AuthRequest request) {
        User user = userRepository.findByLogin(request.login())
                .orElseThrow(() -> new UnauthorizedException(
                        textTemplate.format("exception.access.denied")));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedException(textTemplate.format("exception.access.denied"));
        }
        if (!user.isActive()) {
            throw new AccessDeniedException(textTemplate.format("exception.user.deactivated"));
        }

        if (user.isKicked()) {
            userRepository.resetKick(user.getId());
        }

        return createAuthResponse(user);
    }

    @Override
    public String setAvatar(String userId, MultipartFile file) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException(
                        textTemplate.format("exception.user.not-found")));

        if (file == null || file.isEmpty()) throw new IllegalArgumentException(
                textTemplate.format("exception.file.empty"));
        if (file.getSize() > attachments.avatarMaxSize().toBytes())
            throw new IllegalArgumentException(
                    textTemplate.format("exception.file.too-big",
                            attachments.avatarMaxSize().toMegabytes())
            );

        String type = file.getContentType() == null ? ""
                : file.getContentType().toLowerCase(Locale.ROOT).split(";")[0].trim();
        if (!attachments.isImage(type)) {
            throw new IllegalArgumentException(
                    textTemplate.format("exception.invalid.image-format"));
        }

        String storedTmp;
        try {
            storedTmp = fileStorage.store(UUID.randomUUID().toString(), "tmp", file);
        } catch (Exception e) {
            throw new IllegalStateException(
                    textTemplate.format("exception.file.save")
            );
        }

        String newPath;
        try {
            BufferedImage square = thumbnailService.renderSquare(
                    fileStorage.resolve(storedTmp), attachments.avatarSize());
            if (square == null) throw new IllegalArgumentException(
                    textTemplate.format("exception.file.read")
            );
            newPath = fileStorage.storeImage("avatars/" + userId + "-" +
                    UUID.randomUUID() + ".jpg", square);
        } catch (IOException e) {
            throw new IllegalStateException(
                    textTemplate.format("exception.file.save")
            );
        } finally {
            fileStorage.delete(storedTmp);
        }
        LocalDateTime now = LocalDateTime.now();
        transactionTemplate.executeWithoutResult(status -> {
            userRepository.updateAvatar(userId, newPath, now);
        });

        String old = user.getAvatarPath();
        if (old != null && !old.equals(newPath)) {
            fileStorage.delete(old);
        }

        return UserService.avatarUrl(userId, newPath, now);
    }

    @Override
    @Transactional
    public void clearAvatar(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException(
                        textTemplate.format("exception.user.not-found")
                ));
        userRepository.clearAvatar(userId);
        if (user.getAvatarPath() != null) fileStorage.delete(user.getAvatarPath());
    }

    /**
     * Создаёт ответ аутентификации с JWT токеном.
     *
     * @param user пользователь, для которого создаётся токен
     * @return ответ с токеном, ID, никнеймом и ролью
     */
    private AuthResponse createAuthResponse(User user) {
        String token = jwtUtil.generateToken(user.getId(), user.getLogin(), user.getRole());

        return AuthResponse.builder()
                .token(token)
                .userId(user.getId())
                .nickname(user.getNickname())
                .role(user.getRole())
                .build();
    }

    /**
     * Проверяет существование пользователя.
     *
     * @param id идентификатор пользователя
     * @return {@code true}, если пользователь существует
     * @throws IllegalArgumentException если пользователь не найден
     */
    private boolean isUserPresent(String id) {
        if (userRepository.findById(id).isPresent()) {
            return true;
        }
        throw new IllegalArgumentException(
                textTemplate.format("exception.user.not-found") + id
        );
    }

    @Override
    @Transactional
    public void kickUser(String id) {
        if (isUserPresent(id)) userRepository.kickUser(id, LocalDateTime.now());
    }

    @Override
    @Transactional
    public void deactivateUser(String id) {
        if (isUserPresent(id)) userRepository.deactivateUser(id);
    }

    @Override
    @Transactional
    public void activateUser(String id) {
        if (isUserPresent(id)) userRepository.activateUser(id);
    }

    @Override
    @Transactional
    public void updateNickname(String id, String nickname) {
        userRepository.updateNickname(id, nickname);
    }

    @Override
    @Transactional
    public void updateLastSeenAt(String id) {
        userRepository.updateLastSeen(LocalDateTime.now(), id);
    }

    @Override
    public boolean isAdmin(String id) {
        return userRepository.findById(id).map(User::isAdmin).orElse(false);
    }

    @Override
    public List<UserSummaryDtoResp> searchByLoginOrNickname(String query, String excludeUserId) {
        return userRepository.searchByLoginOrNickname(query, excludeUserId).stream()
                .map(u -> UserSummaryDtoResp.builder()
                        .id(u.getId())
                        .login(u.getLogin())
                        .nickname(u.getNickname())
                        .avatarUrl(UserService.avatarUrl(u.getId(), u.getAvatarPath(), u.getAvatarUpdatedAt()))
                        .build())
                .toList();
    }

    @Override
    public List<User> findAllUsersActiveAndInactive() {
        return userRepository.findAllUsersActiveAndInactive();
    }
}
