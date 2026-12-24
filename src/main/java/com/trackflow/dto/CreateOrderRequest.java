package com.trackflow.dto;

import jakarta.validation.constraints.*;

/**
 * Give productId and quantity to sell a product at today's rate; then itemDescription is optional notes.
 * Without a product, itemDescription is required and quantity must not be sent. The service checks these rules.
 */
public record CreateOrderRequest(
        @NotBlank @Size(max = 100) String customerName,
        @NotBlank @Pattern(regexp = "\\+?[0-9 \\-]{7,20}", message = "must be a valid phone number")
        String customerPhone,
        @NotBlank @Size(max = 255) String pickupAddress,
        @NotBlank @Size(max = 255) String deliveryAddress,
        @Size(max = 255) String itemDescription,
        Long productId,
        @Min(1) @Max(100000) Integer quantity) {
}
