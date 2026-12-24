package com.trackflow;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AdminOrderTest extends IntegrationTest {

    @Test
    void driverCannotUseAdminEndpoints() throws Exception {
        long id = createOrder("Ravi");
        String token = bearer(driver);
        for (var request : new org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder[]{
                get("/api/orders"), get("/api/orders/counts"), get("/api/orders/{id}", id), get("/api/drivers"),
                post("/api/orders").contentType(MediaType.APPLICATION_JSON).content("{}"),
                patch("/api/orders/{id}/assignment", id).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("driverId", driver.getId())))}) {
            mvc.perform(request.header("Authorization", token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
    }

    @Test
    void createdOrderStartsAsCreatedWithHistory() throws Exception {
        long id = createOrder("Ravi");
        mvc.perform(get("/api/orders/{id}", id).header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.order.status").value("CREATED"))
                .andExpect(jsonPath("$.order.driver").doesNotExist())
                .andExpect(jsonPath("$.history.length()").value(1))
                .andExpect(jsonPath("$.history[0].toStatus").value("CREATED"))
                .andExpect(jsonPath("$.history[0].changedBy").value("admin"))
                .andExpect(jsonPath("$.history[0].changedAt").isNotEmpty());
    }

    @Test
    void invalidOrderIsRejected() throws Exception {
        mvc.perform(post("/api/orders").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("customerName", " ", "customerPhone", "abc"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'customerPhone')]").exists())
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'deliveryAddress')]").exists());
        org.junit.jupiter.api.Assertions.assertEquals(0, orders.count());
    }

    @Test
    void assigningWorksOnlyOnceAndOnlyForDrivers() throws Exception {
        long id = createOrder("Ravi");
        String token = bearer(admin);
        mvc.perform(patch("/api/orders/{id}/assignment", id).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("driverId", admin.getId()))))
                .andExpect(status().isBadRequest());
        assign(id, driver);
        mvc.perform(patch("/api/orders/{id}/assignment", id).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("driverId", otherDriver.getId()))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_CHANGE"));
        mvc.perform(get("/api/orders/{id}", id).header("Authorization", token))
                .andExpect(jsonPath("$.order.driver.username").value("driver1"))
                .andExpect(jsonPath("$.history.length()").value(2));
    }

    @Test
    void searchFiltersAndPages() throws Exception {
        createOrder("Ravi Kumar");
        createOrder("Meena");
        long assigned = createOrder("Ravi Teja");
        assign(assigned, driver);
        String token = bearer(admin);
        String today = LocalDate.now(ZoneOffset.UTC).toString();

        mvc.perform(get("/api/orders?q=ravi&size=1&sort=customerName,asc").header("Authorization", token))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content[0].customerName").value("Ravi Kumar"));
        mvc.perform(get("/api/orders?status=ASSIGNED&driverId=" + driver.getId()).header("Authorization", token))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(assigned));
        mvc.perform(get("/api/orders?createdFrom=" + today + "&createdTo=" + today).header("Authorization", token))
                .andExpect(jsonPath("$.totalElements").value(3));
        mvc.perform(get("/api/orders?createdTo=2000-01-01").header("Authorization", token))
                .andExpect(jsonPath("$.totalElements").value(0));
        // % is a normal character, not a wildcard
        mvc.perform(get("/api/orders").param("q", "%").header("Authorization", token))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void badSearchParametersGiveBadRequest() throws Exception {
        String token = bearer(admin);
        for (String query : new String[]{"size=0", "size=101", "page=-1", "sort=password", "sort=status,up",
                "status=LOST", "createdFrom=yesterday"}) {
            mvc.perform(get("/api/orders?" + query).header("Authorization", token))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/orders/999999").header("Authorization", token)).andExpect(status().isNotFound());
    }

    @Test
    void countsAndDrivers() throws Exception {
        createOrder("A");
        assign(createOrder("B"), driver);
        String token = bearer(admin);
        mvc.perform(get("/api/orders/counts").header("Authorization", token))
                .andExpect(jsonPath("$.CREATED").value(1))
                .andExpect(jsonPath("$.ASSIGNED").value(1))
                .andExpect(jsonPath("$.PICKED_UP").value(0))
                .andExpect(jsonPath("$.DELIVERED").value(0));
        mvc.perform(get("/api/drivers").header("Authorization", token))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].username").value("driver1"))
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
    }
}
