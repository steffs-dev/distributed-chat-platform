package ru.otus.java.advanced.graduation.chatapi.user.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import ru.otus.java.advanced.graduation.chatapi.config.properties.AttachmentsProperties;
import ru.otus.java.advanced.graduation.chatapi.config.properties.ValidationProperties;
import ru.otus.java.advanced.graduation.chatapi.storage.api.FileStorage;
import ru.otus.java.advanced.graduation.chatapi.storage.api.ThumbnailService;
import ru.otus.java.advanced.graduation.chatapi.user.dto.UserSummaryDtoResp;
import ru.otus.java.advanced.graduation.chatapi.user.model.User;
import ru.otus.java.advanced.graduation.chatapi.user.repository.UserRepository;
import ru.otus.java.advanced.graduation.chatcommon.dto.AuthRequest;
import ru.otus.java.advanced.graduation.chatcommon.dto.AuthResponse;
import ru.otus.java.advanced.graduation.chatcommon.event.UserRegistrationEvent;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.AccessDeniedException;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.UnauthorizedException;
import ru.otus.java.advanced.graduation.chatcommon.security.JwtUtil;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;
import org.springframework.util.unit.DataSize;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock UserRepository userRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JwtUtil jwtUtil;
    @Mock ApplicationEventPublisher publisher;
    @Mock FileStorage fileStorage;
    @Mock ThumbnailService thumbnailService;
    @Mock TransactionTemplate transactionTemplate;
    @Mock ValidationProperties validation;
    @Mock AttachmentsProperties attachments;
    @Mock MultipartFile file;

    UserServiceImpl service;

    @BeforeEach
    void setUp() {
        TextTemplate tt = mock(TextTemplate.class);
        lenient().when(tt.format(anyString(), any(Object[].class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(tt.format(anyString(), any())).thenAnswer(inv -> inv.getArgument(0));
        service = new UserServiceImpl(userRepository, passwordEncoder, jwtUtil,
                publisher, fileStorage, thumbnailService, transactionTemplate, tt,
                validation, attachments);
    }

    private User user(boolean active, boolean kicked) {
        return User.builder().id("u-1").login("boss").nickname("Boss")
                .passwordHash("$hash").role("USER").isActive(active)
                .kickedAt(kicked ? LocalDateTime.now() : null)
                .createdAt(LocalDateTime.now()).build();
    }

    @Test
    @DisplayName("findById делегирует репозиторию")
    void findByIdDelegates() {
        when(userRepository.findById("u-1")).thenReturn(Optional.of(user(true, false)));
        assertThat(service.findById("u-1")).isPresent();
    }

    @Test
    @DisplayName("findByLogin делегирует репозиторию")
    void findByLoginDelegates() {
        when(userRepository.findByLogin("boss")).thenReturn(Optional.of(user(true, false)));
        assertThat(service.findByLogin("boss")).isPresent();
    }

    @Test
    @DisplayName("updateNickname делегирует")
    void updateNicknameDelegates() {
        service.updateNickname("u-1", "New");
        verify(userRepository).updateNickname("u-1", "New");
    }

    @Test
    @DisplayName("updateLastSeenAt передаёт now в репозиторий")
    void updateLastSeenAtDelegates() {
        service.updateLastSeenAt("u-1");
        verify(userRepository).updateLastSeen(any(LocalDateTime.class), eq("u-1"));
    }

    @Test
    @DisplayName("findAllUsersActiveAndInactive делегирует")
    void findAllDelegates() {
        List<User> users = List.of(user(true, false));
        when(userRepository.findAllUsersActiveAndInactive()).thenReturn(users);
        assertThat(service.findAllUsersActiveAndInactive()).isSameAs(users);
    }

    @Test
    @DisplayName("searchByLoginOrNickname маппит User → UserSummaryDtoResp с avatarUrl")
    void searchMapsToDto() {
        User u = User.builder().id("u-1").login("boss").nickname("Boss")
                .avatarPath("/a").avatarUpdatedAt(LocalDateTime.now()).build();
        when(userRepository.searchByLoginOrNickname("bo", "u-1")).thenReturn(List.of(u));

        List<UserSummaryDtoResp> result = service.searchByLoginOrNickname("bo", "u-1");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).login()).isEqualTo("boss");
        assertThat(result.get(0).avatarUrl()).isNotNull();
    }

    @Test
    @DisplayName("save: null login → IllegalArgumentException, insertUser не вызывается")
    void saveNullLogin() {
        when(validation.loginMin()).thenReturn(3);
        when(validation.loginMax()).thenReturn(20);

        assertThatThrownBy(() -> service.save(new AuthRequest(null, "pass")))
                .isInstanceOf(IllegalArgumentException.class);

        verify(userRepository, never()).insertUser(any());
    }

    @Test
    @DisplayName("save: валидный login, null password → IllegalArgumentException")
    void saveNullPassword() {
        when(validation.loginMin()).thenReturn(3);
        when(validation.loginMax()).thenReturn(20);
        when(validation.passwordMin()).thenReturn(4);

        assertThatThrownBy(() -> service.save(new AuthRequest("boss", null)))
                .isInstanceOf(IllegalArgumentException.class);

        verify(userRepository, never()).insertUser(any());
    }

    @Test
    @DisplayName("save: короткий login → IllegalArgumentException")
    void saveShortLogin() {
        when(validation.loginMin()).thenReturn(3);
        when(validation.loginMax()).thenReturn(20);
        assertThatThrownBy(() -> service.save(new AuthRequest("ab", "pass")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("save: короткий пароль → IllegalArgumentException")
    void saveShortPassword() {
        when(validation.loginMin()).thenReturn(3);
        when(validation.loginMax()).thenReturn(20);
        when(validation.passwordMin()).thenReturn(4);
        assertThatThrownBy(() -> service.save(new AuthRequest("boss", "pa")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("save: успех → insertUser + publishEvent")
    void saveSuccess() {
        when(validation.loginMin()).thenReturn(3);
        when(validation.loginMax()).thenReturn(20);
        when(validation.passwordMin()).thenReturn(4);
        when(passwordEncoder.encode("pass")).thenReturn("$enc");

        service.save(new AuthRequest("boss", "pass"));

        verify(userRepository).insertUser(any(User.class));
        ArgumentCaptor<UserRegistrationEvent> ev = ArgumentCaptor.forClass(UserRegistrationEvent.class);
        verify(publisher).publishEvent(ev.capture());
        assertThat(ev.getValue().login()).isEqualTo("boss");
    }

    @Test
    @DisplayName("login: пользователь не найден → UnauthorizedException")
    void loginNotFound() {
        when(userRepository.findByLogin("ghost")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.login(new AuthRequest("ghost", "p")))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    @DisplayName("login: неверный пароль → UnauthorizedException")
    void loginWrongPassword() {
        when(userRepository.findByLogin("boss")).thenReturn(Optional.of(user(true, false)));
        when(passwordEncoder.matches("wrong", "$hash")).thenReturn(false);
        assertThatThrownBy(() -> service.login(new AuthRequest("boss", "wrong")))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    @DisplayName("login: деактивирован → AccessDeniedException")
    void loginInactive() {
        when(userRepository.findByLogin("boss")).thenReturn(Optional.of(user(false, false)));
        when(passwordEncoder.matches("pass", "$hash")).thenReturn(true);
        assertThatThrownBy(() -> service.login(new AuthRequest("boss", "pass")))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("login: kicked → resetKick + AuthResponse")
    void loginKicked() {
        User u = user(true, true);
        when(userRepository.findByLogin("boss")).thenReturn(Optional.of(u));
        when(passwordEncoder.matches("pass", "$hash")).thenReturn(true);
        when(jwtUtil.generateToken(any(), any(), any())).thenReturn("jwt");

        AuthResponse resp = service.login(new AuthRequest("boss", "pass"));

        assertThat(resp.token()).isEqualTo("jwt");
        verify(userRepository).resetKick("u-1");
    }

    @Test
    @DisplayName("setAvatar: user not found → IllegalArgumentException")
    void setAvatarNotFound() {
        when(userRepository.findById("u-1")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.setAvatar("u-1", file))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("setAvatar: пустой файл → IllegalArgumentException")
    void setAvatarEmpty() {
        when(userRepository.findById("u-1")).thenReturn(Optional.of(user(true, false)));
        when(file.isEmpty()).thenReturn(true);
        assertThatThrownBy(() -> service.setAvatar("u-1", file))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("setAvatar: слишком большой файл → IllegalArgumentException")
    void setAvatarTooBig() {
        when(userRepository.findById("u-1")).thenReturn(Optional.of(user(true, false)));
        when(file.isEmpty()).thenReturn(false);
        when(attachments.avatarMaxSize()).thenReturn(DataSize.ofBytes(10));
        when(file.getSize()).thenReturn(1000L);
        assertThatThrownBy(() -> service.setAvatar("u-1", file))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("setAvatar: не image — IllegalArgumentException")
    void setAvatarWrongType() {
        when(userRepository.findById("u-1")).thenReturn(Optional.of(user(true, false)));
        when(file.isEmpty()).thenReturn(false);
        when(attachments.avatarMaxSize()).thenReturn(DataSize.ofMegabytes(5));
        when(file.getContentType()).thenReturn("application/pdf");
        when(attachments.isImage("application/pdf")).thenReturn(false);
        assertThatThrownBy(() -> service.setAvatar("u-1", file))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("clearAvatar: user not found → IllegalArgumentException")
    void clearAvatarNotFound() {
        when(userRepository.findById("u-1")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.clearAvatar("u-1"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("clearAvatar: с аватаром → clearAvatar + delete старого файла")
    void clearAvatarWithOld() {
        User u = user(true, false);
        u = User.builder().id("u-1").login("boss").avatarPath("/old").build();
        when(userRepository.findById("u-1")).thenReturn(Optional.of(u));

        service.clearAvatar("u-1");

        verify(userRepository).clearAvatar("u-1");
        verify(fileStorage).delete("/old");
    }

    @Test
    @DisplayName("setAvatar: успех без старого аватара — сохраняет, не удаляет старый")
    void setAvatarSuccessNoOld() throws Exception {
        when(userRepository.findById("u-1")).thenReturn(Optional.of(
                User.builder().id("u-1").login("boss").avatarPath(null).build()));
        BufferedImage square = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        stubValidImageUpload(square);
        when(fileStorage.storeImage(anyString(), eq(square))).thenReturn("/avatars/new.jpg");
        stubTransaction();

        String url = service.setAvatar("u-1", file);

        assertThat(url).isNotNull();
        verify(fileStorage).delete("/tmp/x");
        verify(userRepository).updateAvatar(eq("u-1"), eq("/avatars/new.jpg"), any(LocalDateTime.class));
        verify(fileStorage, never()).delete("/old");
    }

    @Test
    @DisplayName("setAvatar: успех со старым аватаром — удаляет старый")
    void setAvatarSuccessWithOld() throws Exception {
        when(userRepository.findById("u-1")).thenReturn(Optional.of(
                User.builder().id("u-1").login("boss").avatarPath("/old").build()));
        BufferedImage square = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        stubValidImageUpload(square);
        when(fileStorage.storeImage(anyString(), eq(square))).thenReturn("/avatars/new.jpg");
        stubTransaction();

        service.setAvatar("u-1", file);

        verify(fileStorage).delete("/old");
        verify(fileStorage).delete("/tmp/x");
    }

    @Test
    @DisplayName("setAvatar: old == newPath → не удаляет (нечего удалять)")
    void setAvatarSameOldPath() throws Exception {
        when(userRepository.findById("u-1")).thenReturn(Optional.of(
                User.builder().id("u-1").login("boss").avatarPath("/avatars/new.jpg").build()));
        BufferedImage square = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        stubValidImageUpload(square);
        when(fileStorage.storeImage(anyString(), eq(square))).thenReturn("/avatars/new.jpg");
        stubTransaction();

        service.setAvatar("u-1", file);

        verify(fileStorage, never()).delete("/avatars/new.jpg");
        verify(fileStorage).delete("/tmp/x");
    }

    @Test
    @DisplayName("setAvatar: content-type с параметрами — base MIME извлекается корректно")
    void setAvatarContentTypeWithParams() throws Exception {
        when(userRepository.findById("u-1")).thenReturn(Optional.of(
                User.builder().id("u-1").avatarPath(null).build()));
        when(file.isEmpty()).thenReturn(false);
        when(attachments.avatarMaxSize()).thenReturn(DataSize.ofMegabytes(5));
        when(file.getSize()).thenReturn(1024L);
        when(file.getContentType()).thenReturn("Image/PNG; charset=utf-8");
        when(attachments.isImage("image/png")).thenReturn(true);
        when(attachments.avatarSize()).thenReturn(256);
        when(fileStorage.store(anyString(), eq("tmp"), eq(file))).thenReturn("/tmp/x");
        when(fileStorage.resolve("/tmp/x")).thenReturn(Path.of("/tmp/x"));
        BufferedImage square = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        when(thumbnailService.renderSquare(any(), eq(256))).thenReturn(square);
        when(fileStorage.storeImage(anyString(), eq(square))).thenReturn("/avatars/new.jpg");
        stubTransaction();

        service.setAvatar("u-1", file);

        verify(attachments).isImage("image/png");  // toLowerCase + split(";")[0] + trim
    }

    @Test
    @DisplayName("setAvatar: null content-type → \"\" → IllegalArgumentException (не image)")
    void setAvatarNullContentType() {
        when(userRepository.findById("u-1")).thenReturn(Optional.of(user(true, false)));
        when(file.isEmpty()).thenReturn(false);
        when(attachments.avatarMaxSize()).thenReturn(DataSize.ofMegabytes(5));
        when(file.getContentType()).thenReturn(null);
        when(attachments.isImage("")).thenReturn(false);

        assertThatThrownBy(() -> service.setAvatar("u-1", file))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("setAvatar: fileStorage.store бросает → IllegalStateException, tmp не создан")
    void setAvatarStoreFails() throws IOException {
        when(userRepository.findById("u-1")).thenReturn(Optional.of(user(true, false)));
        when(file.isEmpty()).thenReturn(false);
        when(attachments.avatarMaxSize()).thenReturn(DataSize.ofMegabytes(5));
        when(file.getContentType()).thenReturn("image/png");
        when(attachments.isImage("image/png")).thenReturn(true);
        when(fileStorage.store(anyString(), eq("tmp"), eq(file)))
                .thenThrow(new RuntimeException("disk full"));

        assertThatThrownBy(() -> service.setAvatar("u-1", file))
                .isInstanceOf(IllegalStateException.class);
        verify(fileStorage, never()).delete(anyString());
    }

    @Test
    @DisplayName("setAvatar: renderSquare вернул null → IllegalArgumentException + delete tmp")
    void setAvatarRenderNull() throws Exception {
        when(userRepository.findById("u-1")).thenReturn(Optional.of(user(true, false)));
        stubValidImageUpload(null);  // renderSquare вернёт null

        assertThatThrownBy(() -> service.setAvatar("u-1", file))
                .isInstanceOf(IllegalArgumentException.class);
        verify(fileStorage).delete("/tmp/x");
        verify(userRepository, never()).updateAvatar(anyString(), anyString(), any());
    }

    @Test
    @DisplayName("setAvatar: storeImage бросает IOException → IllegalStateException + delete tmp")
    void setAvatarStoreImageIOException() throws Exception {
        when(userRepository.findById("u-1")).thenReturn(Optional.of(user(true, false)));
        BufferedImage square = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        stubValidImageUpload(square);
        when(fileStorage.storeImage(anyString(), eq(square)))
                .thenThrow(new IOException("disk full"));

        assertThatThrownBy(() -> service.setAvatar("u-1", file))
                .isInstanceOf(IllegalStateException.class);
        verify(fileStorage).delete("/tmp/x");
        verify(userRepository, never()).updateAvatar(anyString(), anyString(), any());
    }

    private void stubValidImageUpload(BufferedImage square) throws Exception {
        when(file.isEmpty()).thenReturn(false);
        when(attachments.avatarMaxSize()).thenReturn(DataSize.ofMegabytes(5));
        when(file.getSize()).thenReturn(1024L);
        when(file.getContentType()).thenReturn("image/png");
        when(attachments.isImage("image/png")).thenReturn(true);
        when(attachments.avatarSize()).thenReturn(256);
        when(fileStorage.store(anyString(), eq("tmp"), eq(file))).thenReturn("/tmp/x");
        when(fileStorage.resolve("/tmp/x")).thenReturn(Path.of("/tmp/x"));
        when(thumbnailService.renderSquare(eq(Path.of("/tmp/x")), eq(256))).thenReturn(square);
    }

    private void stubTransaction() {
        doAnswer(inv -> {
            Consumer<TransactionStatus> cb = inv.getArgument(0);
            cb.accept(null);
            return null;
        }).when(transactionTemplate).executeWithoutResult(any());
    }

    @Test
    @DisplayName("kickUser: не существует → IllegalArgumentException")
    void kickNotFound() {
        when(userRepository.findById("u-1")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.kickUser("u-1"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("kickUser: успех → repository.kickUser с now")
    void kickSuccess() {
        when(userRepository.findById("u-1")).thenReturn(Optional.of(user(true, false)));
        service.kickUser("u-1");
        verify(userRepository).kickUser(eq("u-1"), any(LocalDateTime.class));
    }

    @Test
    @DisplayName("deactivate/activate: успех делегирует репозиторию")
    void deactivateActivate() {
        when(userRepository.findById("u-1")).thenReturn(Optional.of(user(true, false)));
        service.deactivateUser("u-1");
        service.activateUser("u-1");
        verify(userRepository).deactivateUser("u-1");
        verify(userRepository).activateUser("u-1");
    }

    @Test
    @DisplayName("isAdmin: админ → true; не админ → false; не существует → false")
    void isAdminVariants() {
        User admin = User.builder().id("u-1").role("ADMIN").build();
        User plain = User.builder().id("u-1").role("USER").build();
        when(userRepository.findById("a")).thenReturn(Optional.of(admin));
        when(userRepository.findById("u")).thenReturn(Optional.of(plain));
        when(userRepository.findById("ghost")).thenReturn(Optional.empty());

        assertThat(service.isAdmin("a")).isTrue();
        assertThat(service.isAdmin("u")).isFalse();
        assertThat(service.isAdmin("ghost")).isFalse();
    }
}