package com.trackflow;

import com.sun.net.httpserver.HttpServer;
import com.trackflow.exception.ApiException;
import com.trackflow.payment.RazorpayGateway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Runs the Razorpay code against a small local server, so no account, key or internet is needed. */
class RazorpayGatewayTest {

    HttpServer server;
    final AtomicReference<String> seenAuth = new AtomicReference<>();
    final AtomicReference<String> seenBody = new AtomicReference<>();
    volatile int answer = 200;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/orders", exchange -> {
            seenAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            seenBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] reply = (answer == 200 ? "{\"id\":\"order_TEST123\"}" : "{\"error\":\"secret details\"}").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(answer, reply.length);
            exchange.getResponseBody().write(reply);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    RazorpayGateway gateway() {
        return new RazorpayGateway("rzp_test_key", "test_secret", "http://127.0.0.1:" + server.getAddress().getPort(),
                JsonMapper.builder().build());
    }

    @Test
    void createsAnOrderWithBasicAuthAndTheAmountInPaise() {
        assertEquals("order_TEST123", gateway().createOrder("TF-1", 3750, "INR"));
        assertTrue(seenAuth.get().startsWith("Basic "));
        assertTrue(seenBody.get().contains("\"amount\":3750"));
        assertTrue(seenBody.get().contains("\"receipt\":\"TF-1\""));
    }

    @Test
    void aRefusalBecomesAGenericErrorWithoutTheProvidersDetails() {
        answer = 400;
        ApiException e = assertThrows(ApiException.class, () -> gateway().createOrder("TF-1", 3750, "INR"));
        assertEquals("PAYMENT_GATEWAY_ERROR", e.getCode());
        assertFalse(e.getMessage().contains("secret details"));
    }

    @Test
    void acceptsOnlyTheRealSignature() throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec("test_secret".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String good = HexFormat.of().formatHex(mac.doFinal("order_A|pay_B".getBytes(StandardCharsets.UTF_8)));
        RazorpayGateway gateway = gateway();
        assertTrue(gateway.verify("order_A", "pay_B", good));
        assertFalse(gateway.verify("order_A", "pay_C", good));
        assertFalse(gateway.verify("order_X", "pay_B", good));
        assertFalse(gateway.verify("order_A", "pay_B", "deadbeef"));
    }

    @Test
    void refusesToStartWithoutKeys() {
        assertThrows(IllegalStateException.class,
                () -> new RazorpayGateway("", "", "http://x", JsonMapper.builder().build()));
    }
}
