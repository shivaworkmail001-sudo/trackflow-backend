package com.trackflow;

import com.trackflow.payment.DemoGateway;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.HashMap;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PaymentTest extends ProductSupport {

    long productOrder(String rate, int quantity) throws Exception {
        long product = product("PAY-" + System.nanoTime() % 100000, rate, today(), today().plusDays(9));
        Map<String, Object> body = new HashMap<>(Map.of("customerName", "Meena", "customerPhone", "+91 90000 00000",
                "pickupAddress", "A", "deliveryAddress", "B", "productId", product, "quantity", quantity));
        String response = mvc.perform(post("/api/orders").header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content(json(body))).andReturn().getResponse().getContentAsString();
        return mapper.readTree(response).get("id").asLong();
    }

    ResultActions start(long orderId) throws Exception {
        return mvc.perform(post("/api/orders/{id}/payments", orderId).header("Authorization", bearer(admin)));
    }

    ResultActions verify(long orderId, String providerOrderId, String paymentId, String signature) throws Exception {
        return mvc.perform(post("/api/orders/{id}/payments/verify", orderId).header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("providerOrderId", providerOrderId, "providerPaymentId", paymentId, "signature", signature))));
    }

    String providerOrder(long orderId) throws Exception {
        String body = start(orderId).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).get("providerOrderId").asString();
    }

    @Test
    void startUsesTheSavedTotalInPaise() throws Exception {
        long id = productOrder("12.50", 3);
        start(id).andExpect(status().isCreated())
                .andExpect(jsonPath("$.provider").value("DEMO"))
                .andExpect(jsonPath("$.amountMinor").value(3750))
                .andExpect(jsonPath("$.currency").value("INR"));
    }

    @Test
    void verifyMarksTheOrderPaidAndIsSafeToRepeat() throws Exception {
        long id = productOrder("10.00", 2);
        String providerOrder = providerOrder(id);
        verify(id, providerOrder, "pay_demo_1", DemoGateway.SIGNATURE)
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAID"));
        verify(id, providerOrder, "pay_demo_1", DemoGateway.SIGNATURE).andExpect(status().isOk());
        verify(id, providerOrder, "pay_demo_2", DemoGateway.SIGNATURE)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ALREADY_PAID"));
        mvc.perform(get("/api/orders/{id}", id).header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.order.paid").value(true)).andExpect(jsonPath("$.order.paidAt").exists());
        start(id).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ALREADY_PAID"));
        mvc.perform(get("/api/orders/{id}/payments", id).header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void badProofLeavesTheOrderUnpaid() throws Exception {
        long id = productOrder("10.00", 1);
        String providerOrder = providerOrder(id);
        verify(id, providerOrder, "pay_demo_1", "forged")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PAYMENT_VERIFICATION_FAILED"));
        verify(id, providerOrder, "pay_real_1", DemoGateway.SIGNATURE).andExpect(status().isBadRequest());
        mvc.perform(get("/api/orders/{id}", id).header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.order.paid").value(false));
    }

    @Test
    void aPaymentOfAnotherOrderIsNotFound() throws Exception {
        long first = productOrder("10.00", 1);
        long second = productOrder("10.00", 1);
        String providerOrder = providerOrder(first);
        verify(second, providerOrder, "pay_demo_1", DemoGateway.SIGNATURE).andExpect(status().isNotFound());
    }

    @Test
    void ordersWithoutAnAmountCannotBePaid() throws Exception {
        long plain = createOrder("Plain");
        start(plain).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NO_PAYABLE_AMOUNT"));
        long free = productOrder("0.00", 5);
        start(free).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NO_PAYABLE_AMOUNT"));
    }

    @Test
    void onlyAdminsCanPay() throws Exception {
        long id = productOrder("10.00", 1);
        mvc.perform(post("/api/orders/{id}/payments", id).header("Authorization", bearer(driver)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/orders/{id}/payments", id)).andExpect(status().isUnauthorized());
        start(999999).andExpect(status().isNotFound());
    }
}
