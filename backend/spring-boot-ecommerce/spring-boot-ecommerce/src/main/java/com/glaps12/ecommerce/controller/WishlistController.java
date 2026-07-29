package com.glaps12.ecommerce.controller;

import com.glaps12.ecommerce.dao.ProductRepository;
import com.glaps12.ecommerce.dao.WishlistItemRepository;
import com.glaps12.ecommerce.entity.Product;
import com.glaps12.ecommerce.entity.User;
import com.glaps12.ecommerce.entity.WishlistItem;
import com.glaps12.ecommerce.service.CurrentUserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/wishlist")
public class WishlistController {

    private final WishlistItemRepository wishlistItemRepository;
    private final ProductRepository productRepository;
    private final CurrentUserService currentUserService;

    public WishlistController(WishlistItemRepository wishlistItemRepository,
                              ProductRepository productRepository,
                              CurrentUserService currentUserService) {
        this.wishlistItemRepository = wishlistItemRepository;
        this.productRepository = productRepository;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public ResponseEntity<?> getWishlist(Authentication authentication) {
        User user = currentUserService.requireUser(authentication);
        List<WishlistItem> items = wishlistItemRepository.findByUserId(user.getId());
        List<Map<String, Object>> result = items.stream()
                .map(wi -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("productId", wi.getProduct().getId());
                    item.put("name", wi.getProduct().getName());
                    item.put("unitPrice", wi.getProduct().getUnitPrice());
                    item.put("imageUrl", wi.getProduct().getImageUrl());
                    item.put("unitsInStock", wi.getProduct().getUnitsInStock());
                    item.put("dateAdded", wi.getDateAdded());
                    return item;
                })
                .collect(Collectors.toList());

        return ResponseEntity.ok(Map.of("items", result));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<?> addToWishlist(Authentication authentication, @RequestParam Long productId) {
        User user = currentUserService.requireUser(authentication);
        Optional<Product> optionalProduct = productRepository.findById(productId);
        if (optionalProduct.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("success", false, "message", "Product not found."));
        }

        if (wishlistItemRepository.existsByUserIdAndProductId(user.getId(), productId)) {
            return ResponseEntity.ok(Map.of("success", true, "message", "Already in wishlist."));
        }

        WishlistItem wishlistItem = new WishlistItem();
        wishlistItem.setUser(user);
        wishlistItem.setProduct(optionalProduct.get());
        wishlistItemRepository.save(wishlistItem);

        return ResponseEntity.ok(Map.of("success", true, "message", "Added to wishlist."));
    }

    @DeleteMapping
    @Transactional
    public ResponseEntity<?> removeFromWishlist(Authentication authentication, @RequestParam Long productId) {
        User user = currentUserService.requireUser(authentication);
        wishlistItemRepository.deleteByUserIdAndProductId(user.getId(), productId);
        return ResponseEntity.ok(Map.of("success", true, "message", "Removed from wishlist."));
    }

    @GetMapping("/check")
    public ResponseEntity<?> isWishlisted(Authentication authentication, @RequestParam Long productId) {
        User user = currentUserService.requireUser(authentication);
        boolean exists = wishlistItemRepository.existsByUserIdAndProductId(user.getId(), productId);
        return ResponseEntity.ok(Map.of("wishlisted", exists));
    }
}
