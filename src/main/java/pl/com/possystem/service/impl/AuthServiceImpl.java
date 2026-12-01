package pl.com.possystem.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.com.possystem.config.JWTProvider;
import pl.com.possystem.domain.UserRole;
import pl.com.possystem.domain.AccountStatus;
import pl.com.possystem.domain.StoreStatus;
import pl.com.possystem.entity.Store;
import pl.com.possystem.entity.StoreContact;
import pl.com.possystem.entity.User;
import pl.com.possystem.entity.AuthSession;
import pl.com.possystem.exception.UserException;
import pl.com.possystem.mapper.UserMapper;
import pl.com.possystem.payload.dto.TenantRegistrationRequest;
import pl.com.possystem.payload.dto.UserDTO;
import pl.com.possystem.payload.response.AuthResponse;
import pl.com.possystem.repository.StoreRepository;
import pl.com.possystem.repository.UserRepository;
import pl.com.possystem.repository.AuthSessionRepository;
import pl.com.possystem.service.AuthService;
import pl.com.possystem.service.AccountLifecycleService;

import java.time.LocalDateTime;
import java.util.Locale;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;

    private final PasswordEncoder passwordEncoder;

    private final JWTProvider jwtProvider;

    private final CustomUserImplementation customUserImplementation;
    private final StoreRepository storeRepository;
    private final AccountLifecycleService accountLifecycleService;
    private final AuthSessionRepository authSessionRepository;

    @Value("${jwt.refresh-token-validity-days:14}")
    private long refreshTokenValidityDays;



    @Override
    @Transactional(rollbackFor = Exception.class)
    public AuthResponse signup(TenantRegistrationRequest registration) throws UserException {
        if (registration == null) {
            throw new UserException("Registration details are required");
        }
        String fullName = normalize(registration.getOwnerFullName());
        String email = registration.getOwnerEmail() == null
                ? null : registration.getOwnerEmail().trim().toLowerCase(Locale.ROOT);
        String password = registration.getOwnerPassword();
        String brand = normalize(registration.getStoreBrand());
        if (fullName == null || fullName.isBlank() || fullName.length() > 255) {
            throw new UserException("Owner name is required and must be at most 255 characters");
        }
        if (email == null || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$") || email.length() > 255) {
            throw new UserException("A valid owner email address is required");
        }
        if (password == null || password.isBlank()) {
            throw new UserException("Owner password is required");
        }
        if (password.length() < 8 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new UserException("Owner password must be at least 8 characters and no more than 72 UTF-8 bytes");
        }
        if (brand == null || brand.isBlank() || brand.length() > 255) {
            throw new UserException("Store brand is required and must be at most 255 characters");
        }
        if (registration.getStoreDescription() != null && registration.getStoreDescription().length() > 255) {
            throw new UserException("Store description must be at most 255 characters");
        }
        if (registration.getStoreType() != null && registration.getStoreType().length() > 255) {
            throw new UserException("Store type must be at most 255 characters");
        }
        StoreContact requestedContact = registration.getContact();
        if (requestedContact != null && Stream.of(
                requestedContact.getAddress(), requestedContact.getPhone(), requestedContact.getEmail())
                .anyMatch(value -> value != null && value.length() > 255)) {
            throw new UserException("Store contact fields must be at most 255 characters");
        }
        if (registration.getOwnerPhone() != null && registration.getOwnerPhone().length() > 255) {
            throw new UserException("Owner phone number must be at most 255 characters");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "User with this email already exists");
        }
        if (userRepository.existsByFullNameIgnoreCase(fullName)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "User with this full name already exists");
        }
        if (storeRepository.existsByBrandIgnoreCase(brand)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A store with this brand already exists");
        }

        User newUser = new User();
        newUser.setFullName(fullName);
        newUser.setEmail(email);
        newUser.setPassword(passwordEncoder.encode(password));
        newUser.setRole(UserRole.ROLE_STORE_ADMIN);
        newUser.setStatus(AccountStatus.ACTIVE);
        newUser.setEmailVerified(false);
        newUser.setPhone(registration.getOwnerPhone() == null ? null : registration.getOwnerPhone().trim());
        newUser.setCreatedAt(LocalDateTime.now());
        newUser.setUpdatedAt(LocalDateTime.now());

        User savedUser = userRepository.save(newUser);
        Store store = new Store();
        store.setBrand(brand);
        store.setDescription(registration.getStoreDescription());
        store.setStoreType(registration.getStoreType());
        store.setContact(requestedContact == null ? new StoreContact() : requestedContact);
        store.setStatus(StoreStatus.PENDING);
        store.setStoreAdmin(savedUser);
        Store savedStore = storeRepository.save(store);
        savedUser.setStore(savedStore);
        savedUser = userRepository.save(savedUser);
        accountLifecycleService.sendEmailVerification(savedUser);

        AuthResponse authResponse = new AuthResponse();
        authResponse.setMessage("Registration successful. Confirm your email address to continue.");
        authResponse.setUser(UserMapper.toDTO(savedUser));
        authResponse.setStoreStatus(savedStore.getStatus());
        authResponse.setEmailVerificationRequired(true);

        return authResponse;
    }

    @Override
    @Transactional
    public AuthResponse login(UserDTO userDto) throws UserException {
        String email = userDto.getEmail();
        String password = userDto.getPassword();
        
        Authentication authentication = authenticate(email, password);

        User user = userRepository.findByEmail(email.trim().toLowerCase(Locale.ROOT));
        Store store = getUserStore(user);
        if (store != null && (store.getStatus() == StoreStatus.BLOCKED
                || store.getStatus() == StoreStatus.SUSPENDED)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This store is unavailable");
        }
        SecurityContextHolder.getContext().setAuthentication(authentication);

        user.setLastLogin(LocalDateTime.now());
        userRepository.save(user);

        return createSessionResponse(user, authentication, "User logged in successfully");
    }

    @Override
    @Transactional
    public AuthResponse refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw invalidRefreshToken();
        }

        AuthSession session = authSessionRepository
                .findByRefreshTokenHashForUpdate(hashToken(rawRefreshToken))
                .orElseThrow(this::invalidRefreshToken);
        LocalDateTime now = LocalDateTime.now();
        if (session.getRevokedAt() != null || !session.getExpiresAt().isAfter(now)) {
            throw invalidRefreshToken();
        }

        User user = session.getUser();
        if (user.getStatus() != AccountStatus.ACTIVE || !user.isEmailVerified()
                || user.getCredentialVersion() != session.getCredentialVersion()) {
            throw invalidRefreshToken();
        }
        Store store = getUserStore(user);
        if (store != null && (store.getStatus() == StoreStatus.BLOCKED
                || store.getStatus() == StoreStatus.SUSPENDED)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This store is unavailable");
        }

        String rotatedRefreshToken = newRefreshToken();
        session.setRefreshTokenHash(hashToken(rotatedRefreshToken));
        authSessionRepository.save(session);

        Authentication authentication = new UsernamePasswordAuthenticationToken(
                user.getEmail(), null, List.of(new SimpleGrantedAuthority(user.getRole().name())));
        return createAuthResponse(user, store, authentication, session, rotatedRefreshToken,
                "Token refreshed successfully");
    }

    @Override
    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        authSessionRepository.findByRefreshTokenHashForUpdate(hashToken(rawRefreshToken))
                .ifPresent(session -> {
                    if (session.getRevokedAt() == null) {
                        session.setRevokedAt(LocalDateTime.now());
                        authSessionRepository.save(session);
                    }
                });
    }

    private AuthResponse createSessionResponse(
            User user, Authentication authentication, String message) {
        if (refreshTokenValidityDays <= 0) {
            throw new IllegalStateException("Refresh token validity must be positive");
        }
        String refreshToken = newRefreshToken();
        LocalDateTime now = LocalDateTime.now();
        AuthSession session = new AuthSession();
        session.setUser(user);
        session.setSessionId(UUID.randomUUID().toString());
        session.setRefreshTokenHash(hashToken(refreshToken));
        session.setCredentialVersion(user.getCredentialVersion());
        session.setCreatedAt(now);
        session.setExpiresAt(now.plusDays(refreshTokenValidityDays));
        session = authSessionRepository.save(session);
        return createAuthResponse(user, getUserStore(user), authentication, session, refreshToken, message);
    }

    private AuthResponse createAuthResponse(
            User user,
            Store store,
            Authentication authentication,
            AuthSession session,
            String refreshToken,
            String message) {
        AuthResponse response = new AuthResponse();
        response.setJwt(jwtProvider.generateToken(
                authentication, user.getCredentialVersion(), session.getSessionId()));
        response.setRefreshToken(refreshToken);
        response.setExpiresIn(jwtProvider.getAccessTokenValiditySeconds());
        response.setRefreshTokenExpiresAt(session.getExpiresAt());
        response.setMessage(message);
        response.setUser(UserMapper.toDTO(user));
        response.setEmailVerificationRequired(false);
        if (store != null) {
            response.setStoreStatus(store.getStatus());
        }
        return response;
    }

    private Store getUserStore(User user) {
        Store store = user.getStore() != null
                ? user.getStore()
                : user.getBranch() == null ? null : user.getBranch().getStore();
        if (store == null && user.getRole() == UserRole.ROLE_STORE_ADMIN) {
            store = storeRepository.findByStoreAdminId(user.getId());
        }
        return store;
    }

    private String newRefreshToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hashToken(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private ResponseStatusException invalidRefreshToken() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token is invalid or has expired");
    }

    private Authentication authenticate(String email, String password) throws UserException {

        if (email == null || password == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email and password are required");
        }
        email = email.trim().toLowerCase(Locale.ROOT);

        User user = userRepository.findByEmail(email);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        UserDetails userDetails = customUserImplementation.loadUserByUsername(email);

        if (userDetails == null) {

            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }

        if (!userDetails.isEnabled()) {
            String message = user != null && !user.isEmailVerified()
                    ? "Confirm your email address before signing in"
                    : "This account is disabled";
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, message);
        }

        if( !passwordEncoder.matches(password, userDetails.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }

        return new UsernamePasswordAuthenticationToken(userDetails.getUsername(), null, userDetails.getAuthorities());
    }

    private String normalize(String value) {
        return value == null ? null : value.trim();
    }
}
