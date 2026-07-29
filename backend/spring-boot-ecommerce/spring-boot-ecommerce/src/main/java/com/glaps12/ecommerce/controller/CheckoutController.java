package com.glaps12.ecommerce.controller;

import com.glaps12.ecommerce.dto.CheckoutRequest;
import com.glaps12.ecommerce.dto.OrderResponse;
import com.glaps12.ecommerce.service.CheckoutService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/checkout")
public class CheckoutController {

    private final CheckoutService checkoutService;

    public CheckoutController(CheckoutService checkoutService) {
        this.checkoutService = checkoutService;
    }

    @PostMapping("/purchase")
    public ResponseEntity<OrderResponse> placeOrder(
            @Valid @RequestBody CheckoutRequest request,
            Authentication authentication) {

        OrderResponse response = checkoutService.placeOrder(request, authentication.getName());

        if (!response.isSuccess()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
