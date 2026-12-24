package com.trackflow.dto;

/**
 * What the browser needs to open the checkout. provider is DEMO or RAZORPAY. keyId is the public Razorpay key
 * (empty for the demo). amountMinor is in paise: 12050 means 120.50.
 */
public record StartPaymentResponse(Long paymentId, String provider, String keyId, String providerOrderId,
                                   long amountMinor, String currency, String orderNumber, String customerName,
                                   String customerPhone) {
}
