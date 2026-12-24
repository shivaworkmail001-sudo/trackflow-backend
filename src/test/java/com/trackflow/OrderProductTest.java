package com.trackflow;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.HashMap;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OrderProductTest extends ProductSupport {

    ResultActions order(Long productId, Integer quantity, String notes) throws Exception {
        Map<String, Object> body = new HashMap<>(Map.of("customerName", "Meena", "customerPhone", "+91 90000 00000",
                "pickupAddress", "Warehouse 1", "deliveryAddress", "12 Lake Road"));
        if (productId != null) body.put("productId", productId);
        if (quantity != null) body.put("quantity", quantity);
        if (notes != null) body.put("itemDescription", notes);
        return mvc.perform(post("/api/orders").header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    @Test
    void orderCopiesTodaysRateAndComputesTotal() throws Exception {
        long id = product("ORD-1", "12.50", today().minusDays(1), today().plusDays(10));
        order(id, 4, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.product.sku").value("ORD-1"))
                .andExpect(jsonPath("$.quantity").value(4))
                .andExpect(jsonPath("$.unitRate").value(12.50))
                .andExpect(jsonPath("$.totalAmount").value(50.00))
                .andExpect(jsonPath("$.itemDescription").value("4 x Product ORD-1"));
        order(id, 1, "Handle with care").andExpect(jsonPath("$.itemDescription").value("Handle with care"));
    }

    @Test
    void laterRateChangeDoesNotTouchOldOrders() throws Exception {
        long id = product("ORD-2", "10.00", today(), today().plusDays(10));
        String created = order(id, 2, null).andReturn().getResponse().getContentAsString();
        long orderId = mapper.readTree(created).get("id").asLong();

        String detail = mvc.perform(get("/api/products/{id}", id).header("Authorization", bearer(admin)))
                .andReturn().getResponse().getContentAsString();
        long rateId = mapper.readTree(detail).get("rateSheets").get(0).get("id").asLong();
        mvc.perform(patch("/api/products/{id}/rates/{r}", id, rateId).header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("rate", "99.00", "validFrom", today().toString(),
                                "validTo", today().plusDays(10).toString()))))
                .andExpect(status().isOk());

        mvc.perform(get("/api/orders/{id}", orderId).header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.order.unitRate").value(10.00))
                .andExpect(jsonPath("$.order.totalAmount").value(20.00));
    }

    @Test
    void refusesProductWithoutRateTodayOrInactive() throws Exception {
        long none = product("ORD-3", null, null, null);
        order(none, 1, null).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NO_ACTIVE_RATE"));
        long future = product("ORD-4", "5.00", today().plusDays(2), today().plusDays(9));
        order(future, 1, null).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NO_ACTIVE_RATE"));

        long off = product("ORD-5", "5.00", today(), today().plusDays(9));
        mvc.perform(patch("/api/products/{id}", off).header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("active", false))));
        order(off, 1, null).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PRODUCT_INACTIVE"));
        order(999999L, 1, null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("productId"));
    }

    @Test
    void quantityAndDescriptionRules() throws Exception {
        long id = product("ORD-6", "5.00", today(), today().plusDays(9));
        order(id, null, null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("quantity"));
        order(id, 0, null).andExpect(status().isBadRequest());
        order(null, null, null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("itemDescription"));
        order(null, 3, "Box").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("productId"));
        order(null, null, "Box").andExpect(status().isCreated()).andExpect(jsonPath("$.product").doesNotExist())
                .andExpect(jsonPath("$.totalAmount").doesNotExist());
    }

    @Test
    void driversNeverSeeAmounts() throws Exception {
        long id = product("ORD-7", "8.00", today(), today().plusDays(9));
        long orderId = mapper.readTree(order(id, 3, null).andReturn().getResponse().getContentAsString()).get("id").asLong();
        assign(orderId, driver);
        mvc.perform(get("/api/driver/orders").header("Authorization", bearer(driver)))
                .andExpect(jsonPath("$.content[0].product.name").value("Product ORD-7"))
                .andExpect(jsonPath("$.content[0].quantity").value(3))
                .andExpect(jsonPath("$.content[0].unitRate").doesNotExist())
                .andExpect(jsonPath("$.content[0].totalAmount").doesNotExist());
        mvc.perform(get("/api/driver/orders/{id}", orderId).header("Authorization", bearer(driver)))
                .andExpect(jsonPath("$.order.totalAmount").doesNotExist());
        mvc.perform(patch("/api/driver/orders/{id}/status", orderId).header("Authorization", bearer(driver))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("status", "PICKED_UP"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalAmount").doesNotExist());
    }
}
