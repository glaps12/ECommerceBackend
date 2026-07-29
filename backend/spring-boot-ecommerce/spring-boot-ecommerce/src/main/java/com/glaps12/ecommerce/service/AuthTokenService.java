package com.glaps12.ecommerce.service;

import com.glaps12.ecommerce.dao.UserRepository;
import com.glaps12.ecommerce.entity.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

@Service
public class AuthTokenService {

    private static final int TOKEN_BYTES = 32;

    private final UserRepository userRepository;
    private final SecureRandom secureRandom = new SecureRandom();
    private final Duration tokenTtl;

    public AuthTokenService(
            UserRepository userRepository,
            @Value("${app.auth.token-ttl:PT24H}") Duration tokenTtl) {
        this.userRepository = userRepository;
        this.tokenTtl = tokenTtl;
    }

    @Transactional
    public IssuedToken issueToken(User user) {
        byte[] tokenBytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(tokenBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        Instant expiresAt = Instant.now().plus(tokenTtl);

        user.setAuthTokenHash(hash(rawToken));
        user.setAuthTokenExpiresAt(expiresAt);
        userRepository.save(user);

        return new IssuedToken(rawToken, expiresAt);
    }

    @Transactional(readOnly = true)
    public Optional<User> authenticate(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }
        return userRepository.findByAuthTokenHashAndAuthTokenExpiresAtAfter(hash(rawToken), Instant.now());
    }

    @Transactional
    public void revoke(User user) {
        user.setAuthTokenHash(null);
        user.setAuthTokenExpiresAt(null);
        userRepository.save(user);
    }

    private String hash(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    public record IssuedToken(String value, Instant expiresAt) {
    }
}
