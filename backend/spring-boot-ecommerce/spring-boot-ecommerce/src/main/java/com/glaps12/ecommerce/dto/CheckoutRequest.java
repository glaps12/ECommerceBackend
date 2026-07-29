package com.glaps12.ecommerce.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class CheckoutRequest {
    // Address: either existing ID (logged-in) or inline address (guest)
    private Long addressId;

    @Valid
    private AddressDto inlineAddress;
    private boolean saveAddress;

    // Guest email (required if not logged in)
    private String guestEmail;

    // Card details
    @NotBlank(message = "Card number is required")
    @Pattern(regexp = "[0-9\\s-]{13,23}", message = "Card number format is invalid")
    private String cardNumber;

    @NotBlank(message = "Cardholder name is required")
    @Size(min = 3, max = 160, message = "Cardholder name must be between 3 and 160 characters")
    private String cardHolderName;

    @NotBlank(message = "Expiry month is required")
    @Pattern(regexp = "\\d{1,2}", message = "Expiry month is invalid")
    private String expiryMonth;

    @NotBlank(message = "Expiry year is required")
    @Pattern(regexp = "\\d{2}|\\d{4}", message = "Expiry year is invalid")
    private String expiryYear;

    @NotBlank(message = "CVV is required")
    @Pattern(regexp = "\\d{3,4}", message = "CVV is invalid")
    private String cvv;
}
