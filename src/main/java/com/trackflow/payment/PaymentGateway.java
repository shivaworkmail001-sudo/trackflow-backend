package com.trackflow.payment;

/** The payment provider. DemoGateway needs no account; RazorpayGateway talks to Razorpay. */
public interface PaymentGateway {

    /** Short name saved with each payment: DEMO or RAZORPAY. */
    String provider();

    /** The public key the browser needs to open the checkout. Empty for the demo. */
    String keyId();

    /** Registers the amount with the provider and returns the provider's order id. */
    String createOrder(String receipt, long amountMinor, String currency);

    /** Checks the proof that the browser got from the provider after the customer paid. */
    boolean verify(String providerOrderId, String providerPaymentId, String signature);
}
