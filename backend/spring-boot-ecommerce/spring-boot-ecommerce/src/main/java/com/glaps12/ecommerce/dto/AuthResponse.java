package com.glaps12.ecommerce.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class AuthResponse {
    private boolean success;
    private String message;
    private String email;
    private String firstName;
    private String lastName;
    private String phoneNumber;
    private String birthDate;
    private String token;
    private String tokenExpiresAt;

    public AuthResponse(
            boolean success,
            String message,
            String email,
            String firstName,
            String lastName,
            String phoneNumber,
            String birthDate) {
        this(success, message, email, firstName, lastName, phoneNumber, birthDate, null, null);
    }

    public AuthResponse(
            boolean success,
            String message,
            String email,
            String firstName,
            String lastName,
            String phoneNumber,
            String birthDate,
            String token,
            String tokenExpiresAt) {
        this.success = success;
        this.message = message;
        this.email = email;
        this.firstName = firstName;
        this.lastName = lastName;
        this.phoneNumber = phoneNumber;
        this.birthDate = birthDate;
        this.token = token;
        this.tokenExpiresAt = tokenExpiresAt;
    }
}
