package pl.com.possystem.controller;


import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.com.possystem.payload.dto.AccountTokenRequest;
import pl.com.possystem.payload.dto.EmailRequest;
import pl.com.possystem.payload.dto.PasswordResetRequest;
import pl.com.possystem.payload.dto.RefreshTokenRequest;
import pl.com.possystem.exception.UserException;
import pl.com.possystem.payload.dto.TenantRegistrationRequest;
import pl.com.possystem.payload.dto.UserDTO;
import pl.com.possystem.payload.response.AuthResponse;
import pl.com.possystem.service.AuthService;
import pl.com.possystem.service.AccountLifecycleService;

import java.util.Map;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final AccountLifecycleService accountLifecycleService;



    @PostMapping("/signup")
    public ResponseEntity<AuthResponse> signupHandler(@Valid @RequestBody TenantRegistrationRequest registration) throws UserException {
            return ResponseEntity.status(201).body(authService.signup(registration));
    }


    @PostMapping("/signin")
    public ResponseEntity<AuthResponse> loginHandler(@Valid @RequestBody UserDTO userDto) throws UserException {
        return ResponseEntity.ok(authService.login(userDto));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(authService.refresh(request == null ? null : request.getRefreshToken()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(@Valid @RequestBody(required = false) RefreshTokenRequest request) {
        authService.logout(request == null ? null : request.getRefreshToken());
        return ResponseEntity.ok(Map.of("message", "Session logged out"));
    }

    @PostMapping("/confirm-email")
    public ResponseEntity<Map<String, String>> confirmEmail(@Valid @RequestBody AccountTokenRequest request) {
        accountLifecycleService.confirmEmail(request == null ? null : request.getToken());
        return ResponseEntity.ok(Map.of("message", "Email address confirmed"));
    }

    @PostMapping("/resend-confirmation")
    public ResponseEntity<Map<String, String>> resendConfirmation(@Valid @RequestBody EmailRequest request) {
        accountLifecycleService.resendEmailVerification(request == null ? null : request.getEmail());
        return ResponseEntity.ok(Map.of("message", "If the account needs confirmation, an email has been sent"));
    }

    @PostMapping("/password-reset/request")
    public ResponseEntity<Map<String, String>> requestPasswordReset(@Valid @RequestBody EmailRequest request) {
        accountLifecycleService.requestPasswordReset(request == null ? null : request.getEmail());
        return ResponseEntity.ok(Map.of("message", "If the account exists, password reset instructions have been sent"));
    }

    @PostMapping("/password-reset/confirm")
    public ResponseEntity<Map<String, String>> confirmPasswordReset(@Valid @RequestBody PasswordResetRequest request) {
        accountLifecycleService.resetPassword(
                request == null ? null : request.getToken(),
                request == null ? null : request.getNewPassword());
        return ResponseEntity.ok(Map.of("message", "Password has been reset"));
    }
}
