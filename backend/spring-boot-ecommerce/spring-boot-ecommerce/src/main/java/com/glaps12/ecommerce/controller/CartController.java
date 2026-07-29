package com.glaps12.ecommerce.controller;

import com.glaps12.ecommerce.dao.CartRepository;
import com.glaps12.ecommerce.dao.ProductRepository;
import com.glaps12.ecommerce.dto.CartSyncRequest;
import com.glaps12.ecommerce.entity.Cart;
import com.glaps12.ecommerce.entity.CartItemEntity;
import com.glaps12.ecommerce.entity.Product;
import com.glaps12.ecommerce.entity.User;
import com.glaps12.ecommerce.service.CurrentUserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final CurrentUserService currentUserService;

    public CartController(
            CartRepository cartRepository,
            ProductRepository productRepository,
            CurrentUserService currentUserService) {
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public ResponseEntity<?> getCart(Authentication authentication) {
        User user = currentUserService.requireUser(authentication);
        Optional<Cart> optionalCart = cartRepository.findByUserId(user.getId());
        if (optionalCart.isEmpty() || optionalCart.get().getCartItems().isEmpty()) {
            return ResponseEntity.ok(Map.of("items", List.of()));
        }

        Cart cart = optionalCart.get();
        List<Map<String, Object>> items = cart.getCartItems().stream()
                .map(ci -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("productId", ci.getProduct().getId());
                    item.put("quantity", ci.getQuantity());
                    item.put("name", ci.getProduct().getName());
                    item.put("unitPrice", ci.getProduct().getUnitPrice());
                    item.put("imageUrl", ci.getProduct().getImageUrl());
                    item.put("unitsInStock", ci.getProduct().getUnitsInStock());
                    return item;
                })
                .collect(Collectors.toList());

        return ResponseEntity.ok(Map.of("items", items));
    }

    @PostMapping("/sync")
    @Transactional
    public ResponseEntity<?> syncCart(
            Authentication authentication,
            @Valid @RequestBody CartSyncRequest request) {
        User user = currentUserService.requireUser(authentication);
        Cart cart = cartRepository.findByUserId(user.getId())
                .orElseGet(() -> {
                    Cart newCart = new Cart();
                    newCart.setUser(user);
                    return newCart;
                });

        // Clear existing items
        cart.getCartItems().clear();

        // Add new items from request
        if (request.getItems() != null) {
            Map<Long, Integer> quantitiesByProduct = new LinkedHashMap<>();
            for (CartSyncRequest.CartItemDto itemDto : request.getItems()) {
                quantitiesByProduct.merge(itemDto.getProductId(), itemDto.getQuantity(), Integer::sum);
            }

            for (Map.Entry<Long, Integer> entry : quantitiesByProduct.entrySet()) {
                Product product = productRepository.findById(entry.getKey())
                        .filter(Product::isActive)
                        .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                                HttpStatus.BAD_REQUEST, "A product in the cart is unavailable."));
                int quantity = entry.getValue();
                if (quantity > 99 || quantity > product.getUnitsInStock()) {
                    throw new org.springframework.web.server.ResponseStatusException(
                            HttpStatus.BAD_REQUEST, "Requested quantity exceeds available stock.");
                }

                CartItemEntity cartItem = new CartItemEntity();
                cartItem.setCart(cart);
                cartItem.setProduct(product);
                cartItem.setQuantity(quantity);
                cart.getCartItems().add(cartItem);
            }
        }

        cartRepository.save(cart);
        return ResponseEntity.ok(Map.of("success", true, "message", "Cart synced."));
    }

    @DeleteMapping("/clear")
    @Transactional
    public ResponseEntity<?> clearCart(Authentication authentication) {
        User user = currentUserService.requireUser(authentication);
        Optional<Cart> optionalCart = cartRepository.findByUserId(user.getId());
        if (optionalCart.isPresent()) {
            Cart cart = optionalCart.get();
            cart.getCartItems().clear();
            cartRepository.save(cart);
        }

        return ResponseEntity.ok(Map.of("success", true, "message", "Cart cleared."));
    }
}
