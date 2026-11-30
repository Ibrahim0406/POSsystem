package pl.com.possystem.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import pl.com.possystem.domain.AccountStatus;
import pl.com.possystem.domain.AccountTokenType;
import pl.com.possystem.domain.StoreStatus;
import pl.com.possystem.entity.AccountActionToken;
import pl.com.possystem.entity.Store;
import pl.com.possystem.entity.User;
import pl.com.possystem.repository.AccountActionTokenRepository;
import pl.com.possystem.repository.StoreRepository;
import pl.com.possystem.repository.UserRepository;
import pl.com.possystem.service.AccountLifecycleService;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AccountLifecycleServiceImpl implements AccountLifecycleService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int TOKEN_BYTES = 32;

    private final AccountActionTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final StoreRepository storeRepository;
    private final JavaMailSender mailSender;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.frontend-url:http://localhost:4200}")
    private String frontendUrl;

    @Value("${app.mail.from:no-reply@possystem.local}")
    private String fromAddress;

    @Override
    @Transactional
    public void sendEmailVerification(User user) {
        String token = issueToken(user, AccountTokenType.EMAIL_VERIFICATION, LocalDateTime.now().plusHours(24));
        sendEmail(user.getEmail(), "Potvrdite email adresu",
                "Potvrdite email adresu putem linka: " + frontendLink("/confirm-email", token));
    }

    @Override
    @Transactional
    public void confirmEmail(String rawToken) {
        AccountActionToken token = findValidToken(rawToken, AccountTokenType.EMAIL_VERIFICATION);
        token.setConsumedAt(LocalDateTime.now());
        User user = token.getUser();
        user.setEmailVerified(true);
        userRepository.save(user);
        tokenRepository.save(token);
    }

    @Override
    @Transactional
    public void resendEmailVerification(String email) {
        User user = findUserByEmail(email);
        if (user != null && !user.isEmailVerified() && user.getStatus() == AccountStatus.ACTIVE
                && !hasUnavailableStore(user)) {
            sendEmailVerification(user);
        }
    }

    @Override
    @Transactional
    public void requestPasswordReset(String email) {
        User user = findUserByEmail(email);
        if (user == null || !user.isEmailVerified() || user.getStatus() != AccountStatus.ACTIVE
                || hasUnavailableStore(user)) {
            return;
        }
        String token = issueToken(user, AccountTokenType.PASSWORD_RESET, LocalDateTime.now().plusHours(1));
        sendEmail(user.getEmail(), "Promjena lozinke",
                "Za postavljanje nove lozinke otvorite: " + frontendLink("/reset-password", token));
    }

    @Override
    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        if (newPassword == null || newPassword.isBlank()
                || newPassword.length() < 8
                || newPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Password must be at least 8 characters and no more than 72 UTF-8 bytes");
        }
        AccountActionToken token = findValidToken(rawToken, AccountTokenType.PASSWORD_RESET);
        User user = token.getUser();
        if (user.getStatus() != AccountStatus.ACTIVE || hasUnavailableStore(user)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This account is unavailable");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setCredentialVersion(Math.addExact(user.getCredentialVersion(), 1));
        token.setConsumedAt(LocalDateTime.now());
        userRepository.save(user);
        tokenRepository.save(token);
    }

    private String issueToken(User user, AccountTokenType type, LocalDateTime expiresAt) {
        tokenRepository.deleteByUserIdAndTokenTypeAndConsumedAtIsNull(user.getId(), type);
        byte[] randomBytes = new byte[TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(randomBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        AccountActionToken token = new AccountActionToken();
        token.setUser(user);
        token.setTokenHash(hash(rawToken));
        token.setTokenType(type);
        token.setExpiresAt(expiresAt);
        token.setCreatedAt(LocalDateTime.now());
        tokenRepository.save(token);
        return rawToken;
    }

    private AccountActionToken findValidToken(String rawToken, AccountTokenType type) {
        if (rawToken == null || rawToken.isBlank()) {
            throw invalidToken();
        }
        AccountActionToken token = tokenRepository
                .findUsableTokenForUpdate(hash(rawToken), type)
                .orElseThrow(this::invalidToken);
        if (!token.getExpiresAt().isAfter(LocalDateTime.now())) {
            throw invalidToken();
        }
        return token;
    }

    private ResponseStatusException invalidToken() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "The token is invalid or has expired");
    }

    private User findUserByEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        return userRepository.findByEmail(email.trim().toLowerCase(Locale.ROOT));
    }

    private boolean hasUnavailableStore(User user) {
        Store store = user.getStore() != null
                ? user.getStore()
                : user.getBranch() == null ? null : user.getBranch().getStore();
        if (store == null && user.getRole() == pl.com.possystem.domain.UserRole.ROLE_STORE_ADMIN) {
            store = storeRepository.findByStoreAdminId(user.getId());
        }
        if (store == null || store.getStatus() == null) {
            return false;
        }
        StoreStatus status = store.getStatus();
        return status == StoreStatus.BLOCKED || status == StoreStatus.SUSPENDED;
    }

    private void sendEmail(String recipient, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(recipient);
        message.setSubject(subject);
        message.setText(body);
        mailSender.send(message);
    }

    private String frontendLink(String path, String token) {
        String baseUrl = frontendUrl.endsWith("/")
                ? frontendUrl.substring(0, frontendUrl.length() - 1)
                : frontendUrl;
        return baseUrl + path + "?token=" + token;
    }

    private String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}
