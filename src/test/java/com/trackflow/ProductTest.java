package com.trackflow;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProductTest extends ProductSupport {

    @Test
    void createsProductWithFirstRateAndUppercasesSku() throws Exception {
        mvc.perform(post("/api/products").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("sku", "rice-5kg", "name", "Rice 5 kg", "rate", "120.50",
                                "validFrom", today().toString(), "validTo", today().plusDays(30).toString()))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.product.sku").value("RICE-5KG"))
                .andExpect(jsonPath("$.product.unit").value("unit"))
                .andExpect(jsonPath("$.product.active").value(true))
                .andExpect(jsonPath("$.product.currentRate.rate").value(120.50))
                .andExpect(jsonPath("$.rateSheets[0].status").value("ACTIVE"));
    }

    @Test
    void rejectsDuplicateSku() throws Exception {
        product("DUP-1", null, null, null);
        mvc.perform(post("/api/products").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("sku", "dup-1", "name", "Again"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_SKU"));
    }

    @Test
    void validatesProductFields() throws Exception {
        mvc.perform(post("/api/products").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("sku", "bad sku!", "name", " "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(2));
        // a rate needs both dates
        mvc.perform(post("/api/products").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("sku", "HALF-1", "name", "Half", "rate", "10.00"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("validFrom"));
    }

    @Test
    void updatesProductAndClearsDescription() throws Exception {
        long id = product("UPD-1", null, null, null);
        mvc.perform(patch("/api/products/{id}", id).header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("description", "Nice", "active", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.product.description").value("Nice"))
                .andExpect(jsonPath("$.product.active").value(false))
                .andExpect(jsonPath("$.product.name").value("Product UPD-1"));
        mvc.perform(patch("/api/products/{id}", id).header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("description", ""))))
                .andExpect(jsonPath("$.product.description").doesNotExist());
    }

    @Test
    void rejectsOverlappingRatesButAllowsAdjacentOnes() throws Exception {
        long id = product("OVL-1", "10.00", today(), today().plusDays(9));
        addRate(id, "11.00", today().plusDays(5), today().plusDays(20))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("RATE_OVERLAP"));
        // sharing the last day is an overlap, the next day is fine
        addRate(id, "11.00", today().plusDays(9), today().plusDays(20)).andExpect(status().isConflict());
        addRate(id, "11.00", today().plusDays(10), today().plusDays(20))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("UPCOMING"));
    }

    @Test
    void rejectsRatesThatAlreadyExpiredOrEndBeforeTheyStart() throws Exception {
        long id = product("EXP-1", null, null, null);
        addRate(id, "10.00", today().minusDays(10), today().minusDays(1))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors[0].field").value("validTo"));
        addRate(id, "10.00", today().plusDays(5), today().plusDays(1))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors[0].field").value("validTo"));
    }

    @Test
    void listShowsCurrentAndNextRate() throws Exception {
        long id = product("LST-1", "10.00", today().minusDays(2), today().plusDays(3));
        addRate(id, "12.00", today().plusDays(4), today().plusDays(30)).andExpect(status().isCreated());
        product("LST-2", null, null, null);
        mvc.perform(get("/api/products").param("q", "lst-1").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].currentRate.rate").value(10.00))
                .andExpect(jsonPath("$.content[0].nextRate.rate").value(12.00));
        mvc.perform(get("/api/products").param("sort", "sku,desc").header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.content[0].sku").value("LST-2"))
                .andExpect(jsonPath("$.content[0].currentRate").doesNotExist());
        mvc.perform(get("/api/products").param("sort", "password").header("Authorization", bearer(admin)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void activeRateCanBeExtendedButKeepsItsStartDate() throws Exception {
        long id = product("ACT-1", "10.00", today().minusDays(5), today().plusDays(5));
        String detail = mvc.perform(get("/api/products/{id}", id).header("Authorization", bearer(admin)))
                .andReturn().getResponse().getContentAsString();
        long rateId = mapper.readTree(detail).get("rateSheets").get(0).get("id").asLong();

        mvc.perform(patch("/api/products/{id}/rates/{r}", id, rateId).header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("rate", "10.00", "validFrom", today().minusDays(5).toString(),
                                "validTo", today().plusDays(40).toString()))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.validTo").value(today().plusDays(40).toString()));
        mvc.perform(patch("/api/products/{id}/rates/{r}", id, rateId).header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("rate", "10.00", "validFrom", today().minusDays(4).toString(),
                                "validTo", today().plusDays(40).toString()))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("RATE_STARTED"));
    }

    @Test
    void driverCannotUseProductEndpoints() throws Exception {
        mvc.perform(get("/api/products").header("Authorization", bearer(driver))).andExpect(status().isForbidden());
        mvc.perform(post("/api/products").header("Authorization", bearer(driver))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("sku", "XX", "name", "Y"))))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/products")).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownProductIsNotFound() throws Exception {
        mvc.perform(get("/api/products/{id}", 999999).header("Authorization", bearer(admin)))
                .andExpect(status().isNotFound());
    }
}
