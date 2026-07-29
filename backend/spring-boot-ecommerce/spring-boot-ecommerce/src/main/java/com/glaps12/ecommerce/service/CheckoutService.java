package com.glaps12.ecommerce.service;

import com.glaps12.ecommerce.dao.*;
import com.glaps12.ecommerce.dto.AddressDto;
import com.glaps12.ecommerce.dto.CheckoutRequest;
import com.glaps12.ecommerce.dto.OrderResponse;
import com.glaps12.ecommerce.entity.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class CheckoutService {

    private final OrderRepository orderRepository;
    private final AddressRepository addressRepository;
    private final CartRepository cartRepository;
    private final UserRepository userRepository;

    public CheckoutService(OrderRepository orderRepository, AddressRepository addressRepository,
                           CartRepository cartRepository, UserRepository userRepository) {
        this.orderRepository = orderRepository;
        this.addressRepository = addressRepository;
        this.cartRepository = cartRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public OrderResponse placeOrder(CheckoutRequest request, String email) {
        // 1. Validate card (Luhn + basic checks)
        String cardValidationError = validateCard(request);
        if (cardValidationError != null) {
            return errorResponse(cardValidationError);
        }

        // Checkout is authenticated; never trust an email supplied by the client.
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.UNAUTHORIZED, "Authenticated user no longer exists."));

        // Resolve and validate cart before creating any address/order records.
        Cart cart = cartRepository.findByUserId(user.getId())
                .filter(existingCart -> !existingCart.getCartItems().isEmpty())
                .orElse(null);
        if (cart == null) {
            return errorResponse("Your cart is empty.");
        }
        List<CartItemEntity> cartItems = cart.getCartItems();
        for (CartItemEntity cartItem : cartItems) {
            Product product = cartItem.getProduct();
            if (!product.isActive() || product.getUnitsInStock() < cartItem.getQuantity()) {
                return errorResponse("A product is unavailable or does not have enough stock.");
            }
        }

        // Resolve shipping address.
        Address shippingAddress;
        if (request.getAddressId() != null) {
            Optional<Address> optionalAddress =
                    addressRepository.findByIdAndUserId(request.getAddressId(), user.getId());
            if (optionalAddress.isEmpty()) {
                return errorResponse("Shipping address not found.");
            }
            shippingAddress = optionalAddress.get();
        } else if (request.getInlineAddress() != null) {
            shippingAddress = new Address();
            if (request.isSaveAddress()) {
                shippingAddress.setUser(user);
            }
            mapInlineAddress(request.getInlineAddress(), shippingAddress);
            addressRepository.save(shippingAddress);
        } else {
            return errorResponse("No shipping address provided.");
        }

        // Build order
        Order order = new Order();
        order.setOrderTrackingNumber(UUID.randomUUID().toString());
        order.setUser(user);
        order.setGuestEmail(null);
        order.setShippingAddress(shippingAddress);
        String normalizedCardNumber = request.getCardNumber().replaceAll("[\\s-]", "");
        order.setCardLastFour(normalizedCardNumber.substring(normalizedCardNumber.length() - 4));
        order.setStatus(Order.OrderStatus.PROCESSING);

        BigDecimal totalPrice = BigDecimal.ZERO;
        int totalQuantity = 0;

        for (CartItemEntity ci : cartItems) {
            Product product = ci.getProduct();

            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(order);
            orderItem.setProduct(product);
            orderItem.setQuantity(ci.getQuantity());
            orderItem.setUnitPrice(product.getUnitPrice());
            orderItem.setImageUrl(product.getImageUrl());
            orderItem.setProductName(product.getName());
            order.getOrderItems().add(orderItem);

            totalPrice = totalPrice.add(product.getUnitPrice().multiply(BigDecimal.valueOf(ci.getQuantity())));
            totalQuantity += ci.getQuantity();
            product.setUnitsInStock(product.getUnitsInStock() - ci.getQuantity());
        }

        order.setTotalPrice(totalPrice);
        order.setTotalQuantity(totalQuantity);
        orderRepository.save(order);

        // Clear the cart after a successful order.
        cart.getCartItems().clear();
        cartRepository.save(cart);

        // Build response
        OrderResponse response = new OrderResponse();
        response.setSuccess(true);
        response.setMessage("Order placed successfully!");
        response.setOrderTrackingNumber(order.getOrderTrackingNumber());
        response.setStatus(order.getStatus().name());
        response.setTotalPrice(order.getTotalPrice());
        response.setTotalQuantity(order.getTotalQuantity());
        response.setCardLastFour(order.getCardLastFour());
        response.setDateCreated(order.getDateCreated());
        response.setItems(order.getOrderItems().stream()
                .map(oi -> new OrderResponse.OrderItemDto(
                        oi.getProduct() != null ? oi.getProduct().getId() : null,
                        oi.getProductName(),
                        oi.getImageUrl(),
                        oi.getQuantity(),
                        oi.getUnitPrice()))
                .collect(Collectors.toList()));

        AddressDto addrDto = new AddressDto(
                shippingAddress.getId(), shippingAddress.getLabel(), shippingAddress.getFullName(),
                shippingAddress.getPhoneNumber(), shippingAddress.getCity(), shippingAddress.getDistrict(),
                shippingAddress.getNeighborhood(), shippingAddress.getStreet(), shippingAddress.getBuildingNo(),
                shippingAddress.getApartmentNo(), shippingAddress.getPostalCode(), shippingAddress.getFullAddress());
        response.setShippingAddress(addrDto);

        return response;
    }

    /**
     * Luhn algorithm + basic card validation.
     * Returns null if valid, error message if invalid.
     */
    private String validateCard(CheckoutRequest request) {
        String cardNumber = request.getCardNumber();
        if (cardNumber == null) return "Card number is required.";

        // Strip spaces/dashes
        cardNumber = cardNumber.replaceAll("[\\s-]", "");

        if (cardNumber.length() < 13 || cardNumber.length() > 19) {
            return "Card number must be between 13 and 19 digits.";
        }
        if (!cardNumber.matches("\\d+")) {
            return "Card number must contain only digits.";
        }

        // Luhn check
        if (!luhnCheck(cardNumber)) {
            return "Invalid card number.";
        }

        // Expiry validation
        if (request.getExpiryMonth() == null || request.getExpiryYear() == null) {
            return "Card expiry is required.";
        }
        try {
            int month = Integer.parseInt(request.getExpiryMonth());
            int year = Integer.parseInt(request.getExpiryYear());
            if (month < 1 || month > 12) return "Invalid expiry month.";

            // Accept 2-digit or 4-digit year
            if (year < 100) year += 2000;

            Calendar cal = Calendar.getInstance();
            int currentYear = cal.get(Calendar.YEAR);
            int currentMonth = cal.get(Calendar.MONTH) + 1;

            if (year < currentYear || (year == currentYear && month < currentMonth)) {
                return "Card has expired.";
            }
        } catch (NumberFormatException e) {
            return "Invalid expiry date.";
        }

        // CVV
        if (request.getCvv() == null || !request.getCvv().matches("\\d{3,4}")) {
            return "Invalid CVV.";
        }

        // Cardholder name
        if (request.getCardHolderName() == null || request.getCardHolderName().trim().length() < 3) {
            return "Cardholder name is required.";
        }

        return null; // Valid
    }

    private boolean luhnCheck(String number) {
        int sum = 0;
        boolean alternate = false;
        for (int i = number.length() - 1; i >= 0; i--) {
            int n = Character.getNumericValue(number.charAt(i));
            if (alternate) {
                n *= 2;
                if (n > 9) n -= 9;
            }
            sum += n;
            alternate = !alternate;
        }
        return sum % 10 == 0;
    }

    private void mapInlineAddress(AddressDto dto, Address address) {
        address.setLabel(dto.getLabel() != null ? dto.getLabel() : "Address");
        address.setFullName(dto.getFullName());
        address.setPhoneNumber(dto.getPhoneNumber());
        address.setCity(dto.getCity());
        address.setDistrict(dto.getDistrict());
        address.setNeighborhood(dto.getNeighborhood());
        address.setStreet(dto.getStreet());
        address.setBuildingNo(dto.getBuildingNo());
        address.setApartmentNo(dto.getApartmentNo());
        address.setPostalCode(dto.getPostalCode());
        
        String full = String.format("%s %s No: %s D: %s", 
                address.getNeighborhood() != null ? address.getNeighborhood() : "", 
                address.getStreet() != null ? address.getStreet() : "", 
                address.getBuildingNo() != null ? address.getBuildingNo() : "", 
                address.getApartmentNo() != null ? address.getApartmentNo() : "").trim();
        address.setFullAddress(full.isEmpty() ? null : full);
    }

    private OrderResponse errorResponse(String message) {
        OrderResponse response = new OrderResponse();
        response.setSuccess(false);
        response.setMessage(message);
        return response;
    }
}
