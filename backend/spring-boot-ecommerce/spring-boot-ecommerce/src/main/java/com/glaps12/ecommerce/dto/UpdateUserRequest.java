package com.glaps12.ecommerce.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class UpdateUserRequest {

    @NotBlank(message = "Email is required")
    @Email(message = "Please provide a valid email")
    @Size(max = 254, message = "Email is too long")
    private String email;

    @Size(min = 2, max = 80, message = "First name must be between 2 and 80 characters")
    private String firstName;

    @Size(min = 2, max = 80, message = "Last name must be between 2 and 80 characters")
    private String lastName;

    @Size(max = 72, message = "Current password is too long")
    private String currentPassword;

    @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
    private String newPassword;

    @Pattern(regexp = "^$|^\\+?[0-9]{10,15}$", message = "Phone number format is invalid")
    private String phoneNumber;

    @Pattern(regexp = "^$|^\\d{4}-\\d{2}-\\d{2}$", message = "Birth date must use YYYY-MM-DD format")
    private String birthDate; // Sending as String (ISO) from frontend is easier
}
