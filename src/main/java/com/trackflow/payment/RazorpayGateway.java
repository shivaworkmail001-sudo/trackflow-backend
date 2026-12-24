package com.trackflow.payment;

import com.trackflow.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;

/** Razorpay. Use test keys (rzp_test_...) while developing: no real money moves. */
@Component
@ConditionalOnProperty(name = "app.payments.mode", havingValue = "razorpay")
public class RazorpayGateway implements PaymentGateway {

    private static final Logger log = LoggerFactory.getLogger(RazorpayGateway.class);

    private final String keyId;
    private final String keySecret;
    private final String baseUrl;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public RazorpayGateway(@Value("${app.payments.razorpay.key-id:}") String keyId,
                           @Value("${app.payments.razorpay.key-secret:}") String keySecret,
                           @Value("${app.payments.razorpay.base-url:https://api.razorpay.com}") String baseUrl,
                           ObjectMapper mapper) {
        if (keyId.isBlank() || keySecret.isBlank()) {
            throw new IllegalStateException("PAYMENT_MODE=razorpay needs RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET");
        }
        this.keyId = keyId;
        this.keySecret = keySecret;
        this.baseUrl = baseUrl;
        this.mapper = mapper;
    }

    @Override
    public String provider() {
        return "RAZORPAY";
    }

    @Override
    public String keyId() {
        return keyId;
    }

    @Override
    public String createOrder(String receipt, long amountMinor, String currency) {
        try {
            String body = mapper.writeValueAsString(Map.of("amount", amountMinor, "currency", currency, "receipt", receipt));
            String basic = Base64.getEncoder().encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/v1/orders"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Basic " + basic)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                // The body is not logged or returned: it can contain details that are not for the browser.
                log.warn("Razorpay refused to create an order, HTTP {}", response.statusCode());
                throw gatewayError();
            }
            String id = mapper.readTree(response.body()).path("id").asString("");
            if (id.isBlank()) throw gatewayError();
            return id;
        } catch (IOException e) {
            log.warn("Razorpay could not be reached: {}", e.getClass().getSimpleName());
            throw gatewayError();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw gatewayError();
        }
    }

    @Override
    public boolean verify(String providerOrderId, String providerPaymentId, String signature) {
        byte[] expected = signatureFor(providerOrderId, providerPaymentId, keySecret).getBytes(StandardCharsets.UTF_8);
        // Constant time, so the answer does not leak how many characters matched.
        return MessageDigest.isEqual(expected, signature.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
    }

    /** Razorpay signs "order_id|payment_id" with the key secret (HMAC SHA256, hex). */
    static String signatureFor(String orderId, String paymentId, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal((orderId + "|" + paymentId).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ApiException gatewayError() {
        return new ApiException(HttpStatus.BAD_GATEWAY, "PAYMENT_GATEWAY_ERROR",
                "The payment provider could not be reached. Please try again.");
    }
}
