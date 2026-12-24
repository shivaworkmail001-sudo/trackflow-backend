package com.trackflow.dto;

import com.trackflow.entity.Payment;
import com.trackflow.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponse(Long id, String provider, String providerOrderId, String providerPaymentId,
                              BigDecimal amount, String currency, PaymentStatus status, Instant createdAt,
                              Instant updatedAt) {

    public static PaymentResponse from(Payment p) {
        return new PaymentResponse(p.getId(), p.getProvider(), p.getProviderOrderId(), p.getProviderPaymentId(),
                p.getAmount(), p.getCurrency(), p.getStatus(), p.getCreatedAt(), p.getUpdatedAt());
    }
}
