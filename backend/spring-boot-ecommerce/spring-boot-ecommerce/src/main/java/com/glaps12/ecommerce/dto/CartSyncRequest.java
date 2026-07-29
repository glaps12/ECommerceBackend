package com.glaps12.ecommerce.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class CartSyncRequest {
    @Valid
    @Size(max = 100, message = "Cart cannot contain more than 100 distinct items")
    private List<CartItemDto> items;

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class CartItemDto {
        @NotNull(message = "Product id is required")
        private Long productId;

        @Min(value = 1, message = "Quantity must be at least 1")
        @Max(value = 99, message = "Quantity cannot exceed 99")
        private int quantity;
    }
}
