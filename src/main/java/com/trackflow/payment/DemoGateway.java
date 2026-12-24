package com.trackflow.payment;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * A pretend gateway for trying the screens without an account or money. It accepts any payment id that starts
 * with "pay_demo_". Never use it for real sales: set PAYMENT_MODE=razorpay for that.
 */
@Component
@ConditionalOnProperty(name = "app.payments.mode", havingValue = "demo", matchIfMissing = true)
public class DemoGateway implements PaymentGateway {

    public static final String PAYMENT_PREFIX = "pay_demo_";
    public static final String SIGNATURE = "demo_signature";

    @Override
    public String provider() {
        return "DEMO";
    }

    @Override
    public String keyId() {
        return "";
    }

    @Override
    public String createOrder(String receipt, long amountMinor, String currency) {
        return "order_demo_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
    }

    @Override
    public boolean verify(String providerOrderId, String providerPaymentId, String signature) {
        return providerOrderId.startsWith("order_demo_") && providerPaymentId.startsWith(PAYMENT_PREFIX)
                && SIGNATURE.equals(signature);
    }
}
