package ru.mephi.personalspace.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mephi.personalspace.domain.Profile;
import ru.mephi.personalspace.domain.ProfileVersion;
import ru.mephi.personalspace.domain.User;
import ru.mephi.personalspace.repository.ProfileRepository;
import ru.mephi.personalspace.repository.ProfileVersionRepository;
import ru.mephi.personalspace.repository.UserRepository;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class RegistrationService {
    private final UserRepository users;
    private final ProfileRepository profiles;
    private final ProfileVersionRepository versions;
    private final PasswordEncoder passwordEncoder;

    public RegistrationService(UserRepository users, ProfileRepository profiles,
                               ProfileVersionRepository versions, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.profiles = profiles;
        this.versions = versions;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public void register(String username, String email, String password) {
        username = username.strip().toLowerCase(Locale.ROOT);
        email = email.strip().toLowerCase(Locale.ROOT);

        if (!username.matches("[a-z0-9_-]{3,40}")) {
            throw new IllegalArgumentException("Логин: от 3 до 40 латинских букв, цифр, дефисов или подчёркиваний.");
        }
        if (email.length() > 254 || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
            throw new IllegalArgumentException("Укажите корректный email.");
        }
        if (password.length() < 8 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Пароль должен содержать не менее 8 символов и не более 72 байт.");
        }
        if (users.existsByUsername(username)) {
            throw new IllegalArgumentException("Этот логин уже занят. Выберите другой.");
        }
        if (users.existsByEmail(email)) {
            throw new IllegalArgumentException("Этот email уже используется.");
        }

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(password));
        users.save(user);

        Profile profile = new Profile();
        profile.setUser(user);
        profiles.save(profile);

        ProfileVersion draft = new ProfileVersion();
        draft.setProfile(profile);
        draft.setDisplayName("");
        versions.save(draft);
    }
}
