package ru.mephi.personalspace.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mephi.personalspace.domain.PasswordResetToken;
import ru.mephi.personalspace.repository.PasswordResetTokenRepository;
import ru.mephi.personalspace.repository.UserRepository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

@Service
public class PasswordResetService {
    private final UserRepository users;
    private final PasswordResetTokenRepository tokens;
    private final PasswordEncoder passwords;
    private final BrevoEmailService mail;
    private final String baseUrl;
    private final SecureRandom random = new SecureRandom();

    public PasswordResetService(UserRepository users, PasswordResetTokenRepository tokens,
                                PasswordEncoder passwords, BrevoEmailService mail,
                                @Value("${app.public-base-url:http://localhost:8080}") String baseUrl) {
        this.users = users;
        this.tokens = tokens;
        this.passwords = passwords;
        this.mail = mail;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    @Transactional
    public void request(String email) {
        email = email.strip().toLowerCase(Locale.ROOT);
        if (email.length() > 254) return;
        var found = users.findByEmail(email);
        if (found.isEmpty()) return;
        // All token-creating and token-using transactions lock the same user row.
        var user = users.lockById(found.get().getId()).orElseThrow();
        if (user.getPasswordHash().startsWith("!")) return; // disabled demo account
        Instant now = Instant.now();
        // Tokens live 15 minutes; do not send another within the first minute.
        if (tokens.existsByUser_IdAndExpiresAtAfter(user.getId(), now.plusSeconds(14 * 60))) return;
        invalidateTokens(user.getId(), now);

        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String secret = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setTokenHash(hash(secret));
        token.setExpiresAt(now.plusSeconds(15 * 60));
        tokens.save(token);

        mail.send(user.getEmail(), "Personal Space: восстановление пароля",
                "Для смены пароля откройте ссылку в течение 15 минут:\n"
                + baseUrl + "/reset-password?token=" + secret
                + "\nЕсли вы не запрашивали смену пароля, просто проигнорируйте письмо.");
    }

    @Transactional(readOnly = true)
    public boolean isValid(String secret) {
        return hasValidFormat(secret) && tokens.findByTokenHash(hash(secret))
                .filter(t -> t.getUsedAt() == null && t.getExpiresAt().isAfter(Instant.now()))
                .isPresent();
    }

    @Transactional
    public void reset(String secret, String password, String confirmation) {
        if (!hasValidFormat(secret)) throw invalidToken();
        if (password.length() < 8 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Пароль должен содержать не менее 8 символов и не более 72 байт.");
        }
        if (!password.equals(confirmation)) throw new IllegalArgumentException("Пароли не совпадают.");
        String hash = hash(secret);
        // First read only the user's id, then lock the user, then load the token.
        Long userId = tokens.findUserIdByHash(hash).orElseThrow(this::invalidToken);
        var user = users.lockById(userId).orElseThrow(this::invalidToken);
        Instant now = Instant.now();
        var token = tokens.findByTokenHash(hash).orElseThrow(this::invalidToken);
        if (token.getUsedAt() != null || !token.getExpiresAt().isAfter(now)
                || user.getPasswordHash().startsWith("!")) throw invalidToken();
        user.setPasswordHash(passwords.encode(password));
        invalidateTokens(userId, now);
    }

    private void invalidateTokens(Long userId, Instant now) {
        for (var token : tokens.findByUser_IdAndUsedAtIsNull(userId)) {
            token.setUsedAt(now);
        }
    }

    private boolean hasValidFormat(String secret) {
        return secret != null && secret.matches("[A-Za-z0-9_-]{43}");
    }

    private IllegalArgumentException invalidToken() {
        return new IllegalArgumentException("Ссылка недействительна или уже использована. Запросите новую.");
    }

    private String hash(String secret) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
