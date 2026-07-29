package com.glaps12.ecommerce.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AddressDto {
    private Long id;

    @NotBlank(message = "Address label is required")
    @Size(max = 50, message = "Address label is too long")
    private String label;

    @NotBlank(message = "Full name is required")
    @Size(min = 3, max = 160, message = "Full name must be between 3 and 160 characters")
    private String fullName;

    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = "^\\+?[0-9]{10,15}$", message = "Phone number format is invalid")
    private String phoneNumber;

    @NotBlank(message = "City is required")
    @Size(max = 100, message = "City is too long")
    private String city;

    @Size(max = 100, message = "District is too long")
    private String district;

    @Size(max = 120, message = "Neighborhood is too long")
    private String neighborhood;

    @Size(max = 160, message = "Street is too long")
    private String street;

    @Size(max = 30, message = "Building number is too long")
    private String buildingNo;

    @Size(max = 30, message = "Apartment number is too long")
    private String apartmentNo;

    @Size(max = 20, message = "Postal code is too long")
    private String postalCode;

    private String fullAddress;
}
