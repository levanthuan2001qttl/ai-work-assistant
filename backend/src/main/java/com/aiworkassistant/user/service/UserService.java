package com.aiworkassistant.user.service;

import com.aiworkassistant.common.exception.BusinessException;
import com.aiworkassistant.common.exception.ErrorCode;
import com.aiworkassistant.common.exception.NotFoundException;
import com.aiworkassistant.user.api.NewUserAccount;
import com.aiworkassistant.user.api.PasswordChangedEvent;
import com.aiworkassistant.user.api.UserAccounts;
import com.aiworkassistant.user.api.UserPreferences;
import com.aiworkassistant.user.api.UserResponse;
import com.aiworkassistant.user.domain.User;
import com.aiworkassistant.user.domain.UserSettings;
import com.aiworkassistant.user.dto.ChangePasswordRequest;
import com.aiworkassistant.user.dto.UpdateProfileRequest;
import com.aiworkassistant.user.dto.UserSettingsRequest;
import com.aiworkassistant.user.dto.UserSettingsResponse;
import com.aiworkassistant.user.mapper.UserMapper;
import com.aiworkassistant.user.repository.UserRepository;
import com.aiworkassistant.user.repository.UserSettingsRepository;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@Transactional(readOnly = true)
public class UserService implements UserAccounts, UserPreferences {

    private final UserRepository users;
    private final UserSettingsRepository settingsRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper mapper;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    /** Hash giả để thời gian xử lý khi email không tồn tại giống khi sai mật khẩu (tránh dò email). */
    private final String dummyPasswordHash;

    public UserService(
            UserRepository users,
            UserSettingsRepository settingsRepository,
            PasswordEncoder passwordEncoder,
            UserMapper mapper,
            ApplicationEventPublisher events,
            Clock clock) {
        this.users = users;
        this.settingsRepository = settingsRepository;
        this.passwordEncoder = passwordEncoder;
        this.mapper = mapper;
        this.events = events;
        this.clock = clock;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    // ---- UserAccounts (dùng bởi module auth) ----

    @Override
    @Transactional
    public UserResponse register(NewUserAccount account) {
        String email = UserAccounts.normalizeEmail(account.email());
        if (users.existsByNormalizedEmail(email)) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }
        User user = User.create(
                email,
                passwordEncoder.encode(account.rawPassword()),
                account.fullName().trim(),
                account.timezone(),
                account.locale());
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            // Hai request đăng ký cùng email chạy song song
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }
        settingsRepository.save(UserSettings.defaultsFor(user.getId()));
        return mapper.toResponse(user);
    }

    @Override
    @Transactional
    public UserResponse authenticate(String email, String rawPassword) {
        Optional<User> found = users.findByNormalizedEmail(UserAccounts.normalizeEmail(email));
        if (found.isEmpty()) {
            passwordEncoder.matches(rawPassword, dummyPasswordHash);
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }
        User user = found.get();
        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }
        if (!user.isActive()) {
            throw new BusinessException(ErrorCode.ACCOUNT_LOCKED);
        }
        user.recordLogin(clock.instant());
        return mapper.toResponse(user);
    }

    @Override
    public Optional<UserResponse> findActiveById(UUID userId) {
        return users.findById(userId).filter(User::isActive).map(mapper::toResponse);
    }

    // ---- UserPreferences (dùng bởi module reminder) ----

    @Override
    public Optional<ReminderPreferences> reminderPreferences(UUID userId) {
        return users.findById(userId)
                .filter(User::isActive)
                .flatMap(user -> settingsRepository
                        .findById(userId)
                        .map(settings -> new ReminderPreferences(
                                toZone(user.getTimezone()),
                                settings.getDefaultReminderMinutes(),
                                settings.getQuietHoursStart(),
                                settings.getQuietHoursEnd(),
                                user.getLocale())));
    }

    private static ZoneId toZone(String timezone) {
        try {
            return ZoneId.of(timezone);
        } catch (DateTimeException ex) {
            return ZoneId.of(DEFAULT_TIMEZONE);
        }
    }

    // ---- Hồ sơ & cài đặt của người dùng hiện tại ----

    public UserResponse getProfile(UUID userId) {
        return mapper.toResponse(load(userId));
    }

    @Transactional
    public UserResponse updateProfile(UUID userId, UpdateProfileRequest request) {
        User user = load(userId);
        user.updateProfile(request.fullName().trim(), request.timezone(), request.locale());
        return mapper.toResponse(user);
    }

    /** Đổi mật khẩu; các phiên đăng nhập khác bị thu hồi qua {@link PasswordChangedEvent}. */
    @Transactional
    public void changePassword(UUID userId, UUID currentSessionId, ChangePasswordRequest request) {
        User user = load(userId);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.INCORRECT_PASSWORD);
        }
        user.changePasswordHash(passwordEncoder.encode(request.newPassword()));
        events.publishEvent(new PasswordChangedEvent(userId, currentSessionId));
    }

    public UserSettingsResponse getSettings(UUID userId) {
        return mapper.toResponse(loadSettings(userId));
    }

    @Transactional
    public UserSettingsResponse updateSettings(UUID userId, UserSettingsRequest request) {
        UserSettings settings = loadSettings(userId);
        List<Integer> days = request.workDays().stream().distinct().sorted().toList();
        short[] workDays = new short[days.size()];
        for (int i = 0; i < days.size(); i++) {
            workDays[i] = days.get(i).shortValue();
        }
        settings.update(
                request.workStartTime(),
                request.workEndTime(),
                workDays,
                request.defaultReminderMinutes(),
                request.quietHoursStart(),
                request.quietHoursEnd());
        return mapper.toResponse(settings);
    }

    /** Xóa tài khoản và toàn bộ dữ liệu (ON DELETE CASCADE ở database). */
    @Transactional
    public void deleteAccount(UUID userId, String password) {
        User user = load(userId);
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.INCORRECT_PASSWORD);
        }
        settingsRepository.deleteById(userId);
        users.delete(user);
        log.info("User account deleted: {}", userId);
    }

    private User load(UUID userId) {
        return users.findById(userId).orElseThrow(NotFoundException::new);
    }

    private UserSettings loadSettings(UUID userId) {
        return settingsRepository.findById(userId).orElseThrow(NotFoundException::new);
    }
}
