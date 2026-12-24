package com.trackflow.dto;

import com.trackflow.entity.Order;
import com.trackflow.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;

/** product, quantity, unitRate and totalAmount are null for orders without a product. Drivers never get the amounts. */
public record OrderResponse(Long id, String orderNumber, String customerName, String customerPhone,
                            String pickupAddress, String deliveryAddress, String itemDescription,
                            OrderStatus status, DriverResponse driver, ProductRef product, Integer quantity,
                            BigDecimal unitRate, BigDecimal totalAmount, boolean paid, Instant paidAt,
                            Instant createdAt, Instant updatedAt) {

    public static OrderResponse from(Order o) {
        return build(o, o.getUnitRate(), o.getTotalAmount());
    }

    /** Same as from, without the prices. */
    public static OrderResponse forDriver(Order o) {
        return build(o, null, null);
    }

    private static OrderResponse build(Order o, BigDecimal unitRate, BigDecimal totalAmount) {
        return new OrderResponse(o.getId(), o.getOrderNumber(), o.getCustomerName(), o.getCustomerPhone(),
                o.getPickupAddress(), o.getDeliveryAddress(), o.getItemDescription(), o.getStatus(),
                o.getDriver() == null ? null : DriverResponse.from(o.getDriver()),
                ProductRef.from(o.getProduct()), o.getQuantity(), unitRate, totalAmount,
                o.isPaid(), o.getPaidAt(), o.getCreatedAt(), o.getUpdatedAt());
    }
}
