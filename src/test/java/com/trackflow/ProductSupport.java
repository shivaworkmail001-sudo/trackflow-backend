package com.trackflow;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Helpers for tests that need products and rate sheets. */
abstract class ProductSupport extends IntegrationTest {

    @Autowired Clock clock;

    LocalDate today() {
        return LocalDate.now(clock);
    }

    /** Creates a product through the API and returns its id. rate may be null for a product without a rate. */
    long product(String sku, String rate, LocalDate from, LocalDate to) throws Exception {
        Map<String, Object> body = new HashMap<>(Map.of("sku", sku, "name", "Product " + sku, "unit", "box"));
        if (rate != null) {
            body.put("rate", rate);
            body.put("validFrom", from.toString());
            body.put("validTo", to.toString());
        }
        String response = mvc.perform(post("/api/products").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(response).get("product").get("id").asLong();
    }

    ResultActions addRate(long productId, String rate, LocalDate from, LocalDate to) throws Exception {
        return mvc.perform(post("/api/products/{id}/rates", productId).header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("rate", rate, "validFrom", from.toString(), "validTo", to.toString()))));
    }
}
