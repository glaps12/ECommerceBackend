package com.glaps12.ecommerce.controller;

import com.glaps12.ecommerce.dao.UserRepository;
import com.glaps12.ecommerce.dto.AuthResponse;
import com.glaps12.ecommerce.dto.LoginRequest;
import com.glaps12.ecommerce.dto.SignupRequest;
import com.glaps12.ecommerce.dto.VerifyEmailRequest;
import com.glaps12.ecommerce.entity.User;
import com.glaps12.ecommerce.service.AuthTokenService;
import com.glaps12.ecommerce.service.CurrentUserService;
import com.glaps12.ecommerce.service.EmailService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Optional;

import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final AuthTokenService authTokenService;
    private final CurrentUserService currentUserService;
    private final SecureRandom secureRandom = new SecureRandom();
    private final java.time.Duration verificationCodeTtl;
    private final java.time.Duration loginLockDuration;
    private final boolean exposeVerificationCode;

    public AuthController(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            EmailService emailService,
            AuthTokenService authTokenService,
            CurrentUserService currentUserService,
            @org.springframework.beans.factory.annotation.Value(
                    "${app.auth.verification-code-ttl:PT10M}") java.time.Duration verificationCodeTtl,
            @org.springframework.beans.factory.annotation.Value(
                    "${app.auth.login-lock-duration:PT15M}") java.time.Duration loginLockDuration,
            @org.springframework.beans.factory.annotation.Value(
                    "${app.auth.expose-verification-code:false}") boolean exposeVerificationCode) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.authTokenService = authTokenService;
        this.currentUserService = currentUserService;
        this.verificationCodeTtl = verificationCodeTtl;
        this.loginLockDuration = loginLockDuration;
        this.exposeVerificationCode = exposeVerificationCode;
    }

    @PostMapping("/signup")
    public ResponseEntity<AuthResponse> signup(@Valid @RequestBody SignupRequest request) {
        String email = normalizeEmail(request.getEmail());
        Optional<User> existingUser = userRepository.findByEmail(email);

        if (existingUser.isPresent() && existingUser.get().isEnabled()) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(new AuthResponse(false, "Email is already in use.", email, null, null, null, null));
        }

        User user = existingUser.orElseGet(User::new);
        user.setFirstName(request.getFirstName() == null ? "" : request.getFirstName().trim());
        user.setLastName(request.getLastName() == null ? "" : request.getLastName().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setProvider(User.AuthProvider.LOCAL);
        user.setEnabled(false);

        String code = generateVerificationCode();
        user.setVerificationCode(passwordEncoder.encode(code));
        user.setVerificationCodeExpiresAt(Instant.now().plus(verificationCodeTtl));
        user.setVerificationAttempts(0);

        userRepository.save(user);
        try {
            emailService.sendVerificationEmail(user.getEmail(), code);
        } catch (EmailService.EmailDeliveryException exception) {
            return ResponseEntity
                    .status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(new AuthResponse(false,
                            "Account was created, but the verification email could not be sent. Please try resending the code.",
                            user.getEmail(), null, null, null, null));
        }

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(new AuthResponse(true, verificationMessage("Verification code created.", code), user.getEmail(),
                        null, null, null, null));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {

        Optional<User> optionalUser = userRepository.findByEmail(normalizeEmail(request.getEmail()));

        if (optionalUser.isEmpty()) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(new AuthResponse(false, "Invalid email or password.", null, null, null, null, null));
        }

        User user = optionalUser.get();

        if (user.getLoginLockedUntil() != null && user.getLoginLockedUntil().isAfter(Instant.now())) {
            return ResponseEntity
                    .status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(new AuthResponse(false, "Too many login attempts. Please try again later.", null, null, null, null, null));
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            registerFailedLogin(user);
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(new AuthResponse(false, "Invalid email or password.", null, null, null, null, null));
        }

        if (!user.isEnabled()) {
            return ResponseEntity
                    .status(HttpStatus.FORBIDDEN)
                    .body(new AuthResponse(false, "Please verify your email first.", user.getEmail(), null, null, null, null));
        }

        user.setFailedLoginAttempts(0);
        user.setLoginLockedUntil(null);
        AuthTokenService.IssuedToken issuedToken = authTokenService.issueToken(user);
        return ResponseEntity.ok(toAuthResponse(
                true,
                "Login successful.",
                user,
                issuedToken.value(),
                issuedToken.expiresAt().toString()));
    }

    @PostMapping("/verify-email")
    public ResponseEntity<AuthResponse> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        Optional<User> optionalUser = userRepository.findByEmail(normalizeEmail(request.getEmail()));

        if (optionalUser.isEmpty()) {
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(new AuthResponse(false, "User not found.", null, null, null, null, null));
        }

        User user = optionalUser.get();

        if (user.isEnabled()) {
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(new AuthResponse(false, "Email is already verified.", null, null, null, null, null));
        }

        if (user.getVerificationCodeExpiresAt() == null
                || user.getVerificationCodeExpiresAt().isBefore(Instant.now())) {
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(new AuthResponse(false, "Verification code has expired.", null, null, null, null, null));
        }

        if (user.getVerificationAttempts() >= 5) {
            return ResponseEntity
                    .status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(new AuthResponse(false, "Too many attempts. Request a new verification code.", null, null, null, null, null));
        }

        if (user.getVerificationCode() == null
                || !passwordEncoder.matches(request.getCode(), user.getVerificationCode())) {
            user.setVerificationAttempts(user.getVerificationAttempts() + 1);
            userRepository.save(user);
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(new AuthResponse(false, "Invalid verification code.", null, null, null, null, null));
        }

        user.setEnabled(true);
        user.setVerificationCode(null);
        user.setVerificationCodeExpiresAt(null);
        user.setVerificationAttempts(0);
        userRepository.save(user);

        return ResponseEntity.ok(toAuthResponse(true, "Email verified successfully.", user, null, null));
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<AuthResponse> resendVerification(
            @Valid @RequestBody com.glaps12.ecommerce.dto.ResendVerificationRequest request) {
        Optional<User> optionalUser = userRepository.findByEmail(normalizeEmail(request.getEmail()));

        if (optionalUser.isEmpty() || optionalUser.get().isEnabled()) {
            // Keep this response deliberately generic to avoid revealing registered addresses.
            return ResponseEntity.ok(new AuthResponse(true,
                    "If this email is awaiting verification, a new code has been sent.",
                    null, null, null, null, null));
        }

        User user = optionalUser.get();
        String code = generateVerificationCode();
        user.setVerificationCode(passwordEncoder.encode(code));
        user.setVerificationCodeExpiresAt(Instant.now().plus(verificationCodeTtl));
        user.setVerificationAttempts(0);
        userRepository.save(user);

        try {
            emailService.sendVerificationEmail(user.getEmail(), code);
        } catch (EmailService.EmailDeliveryException exception) {
            return ResponseEntity
                    .status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(new AuthResponse(false,
                            "Verification email could not be sent. Please try again later.",
                            null, null, null, null, null));
        }

        return ResponseEntity.ok(new AuthResponse(true,
                verificationMessage("A new verification code was created.", code),
                null, null, null, null, null));
    }

    @GetMapping("/profile")
    public ResponseEntity<AuthResponse> getProfile(Authentication authentication) {
        User user = currentUserService.requireUser(authentication);
        return ResponseEntity.ok(toAuthResponse(true, "Profile retrieved successfully.", user, null, null));
    }

    @PutMapping("/update")
    @Transactional
    public ResponseEntity<AuthResponse> updateUser(
            @Valid @RequestBody com.glaps12.ecommerce.dto.UpdateUserRequest request,
            Authentication authentication) {
        User user = currentUserService.requireUser(authentication);
        String newEmail = normalizeEmail(request.getEmail());
        boolean emailChanged = !user.getEmail().equals(newEmail);
        boolean passwordChanged = request.getNewPassword() != null && !request.getNewPassword().isBlank();

        if (emailChanged && userRepository.existsByEmail(newEmail)) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(new AuthResponse(false, "New email is already in use.", null, null, null, null, null));
        }

        if ((emailChanged || passwordChanged)
                && (request.getCurrentPassword() == null
                || !passwordEncoder.matches(request.getCurrentPassword(), user.getPassword()))) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(new AuthResponse(false, "Current password is incorrect.", null, null, null, null, null));
        }

        user.setEmail(newEmail);

        if (request.getFirstName() != null && !request.getFirstName().isBlank()) {
            user.setFirstName(request.getFirstName().trim());
        }
        if (request.getLastName() != null && !request.getLastName().isBlank()) {
            user.setLastName(request.getLastName().trim());
        }

        if (passwordChanged) {
            user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        }

        if (request.getPhoneNumber() != null) {
            user.setPhoneNumber(request.getPhoneNumber().trim());
        }
        if (request.getBirthDate() != null && !request.getBirthDate().isBlank()) {
            try {
                user.setBirthDate(LocalDate.parse(request.getBirthDate()));
            } catch (Exception e) {
                return ResponseEntity
                        .status(HttpStatus.BAD_REQUEST)
                        .body(new AuthResponse(false, "Birth date must use YYYY-MM-DD format.", null, null, null, null, null));
            }
        }

        userRepository.save(user);

        return ResponseEntity.ok(toAuthResponse(
                true,
                "Your personal details have been successfully changed.",
                user,
                null,
                null));
    }

    @PostMapping("/logout")
    public ResponseEntity<java.util.Map<String, Object>> logout(Authentication authentication) {
        User user = currentUserService.requireUser(authentication);
        authTokenService.revoke(user);
        return ResponseEntity.ok(java.util.Map.of("success", true, "message", "Logged out."));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private String generateVerificationCode() {
        return String.format("%06d", secureRandom.nextInt(1_000_000));
    }

    private String verificationMessage(String message, String code) {
        return exposeVerificationCode ? message + " Demo code: " + code : message;
    }

    private void registerFailedLogin(User user) {
        int attempts = user.getFailedLoginAttempts() + 1;
        user.setFailedLoginAttempts(attempts);
        if (attempts >= 5) {
            user.setLoginLockedUntil(Instant.now().plus(loginLockDuration));
            user.setFailedLoginAttempts(0);
        }
        userRepository.save(user);
    }

    private AuthResponse toAuthResponse(
            boolean success,
            String message,
            User user,
            String token,
            String tokenExpiresAt) {
        return new AuthResponse(
                success,
                message,
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.getPhoneNumber(),
                user.getBirthDate() != null ? user.getBirthDate().toString() : null,
                token,
                tokenExpiresAt);
    }
}
