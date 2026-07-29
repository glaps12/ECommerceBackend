package com.glaps12.ecommerce.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.Date;

@Entity
@Data
@Table(name = "user")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "first_name", nullable = false)
    private String firstName;

    @Column(name = "last_name", nullable = false)
    private String lastName;

    @Column(name = "email", nullable = false, unique = true)
    private String email;

    @Column(name = "password")
    @JsonIgnore
    private String password;

    @Column(name = "provider", nullable = false)
    @Enumerated(EnumType.STRING)
    private AuthProvider provider = AuthProvider.LOCAL;

    @Column(name = "enabled")
    private boolean enabled = false;

    @Column(name = "verification_code", length = 64)
    @JsonIgnore
    private String verificationCode;

    @Column(name = "verification_code_expires_at")
    @JsonIgnore
    private Instant verificationCodeExpiresAt;

    @Column(name = "verification_attempts", nullable = false)
    @JsonIgnore
    private int verificationAttempts;

    @Column(name = "auth_token_hash", length = 64, unique = true)
    @JsonIgnore
    private String authTokenHash;

    @Column(name = "auth_token_expires_at")
    @JsonIgnore
    private Instant authTokenExpiresAt;

    @Column(name = "failed_login_attempts", nullable = false)
    @JsonIgnore
    private int failedLoginAttempts;

    @Column(name = "login_locked_until")
    @JsonIgnore
    private Instant loginLockedUntil;

    @Column(name = "phone_number")
    private String phoneNumber;

    @Column(name = "birth_date")
    private java.time.LocalDate birthDate;

    @Column(name = "date_created")
    @CreationTimestamp
    private Date dateCreated;

    public enum AuthProvider {
        LOCAL, GOOGLE, FACEBOOK, INSTAGRAM
    }
}
