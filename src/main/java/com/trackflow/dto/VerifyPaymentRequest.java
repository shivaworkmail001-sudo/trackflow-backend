package com.trackflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The three values Razorpay Checkout hands to the browser after a payment. */
public record VerifyPaymentRequest(
        @NotBlank @Size(max = 64) String providerOrderId,
        @NotBlank @Size(max = 64) String providerPaymentId,
        @NotBlank @Size(max = 200) String signature) {
}
