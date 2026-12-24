package com.trackflow;

import com.trackflow.entity.Order;
import com.trackflow.entity.OrderStatus;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DriverOrderTest extends IntegrationTest {

    private ResultActions move(String token, long id, String status) throws Exception {
        return mvc.perform(patch("/api/driver/orders/{id}/status", id).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("status", status))));
    }

    @Test
    void driverSeesOnlyOwnOrders() throws Exception {
        long mine = createOrder("Mine");
        assign(mine, driver);
        long theirs = createOrder("Theirs");
        assign(theirs, otherDriver);
        createOrder("Unassigned");
        String token = bearer(driver);

        mvc.perform(get("/api/driver/orders").header("Authorization", token))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(mine));
        mvc.perform(get("/api/driver/orders/{id}", theirs).header("Authorization", token))
                .andExpect(status().isNotFound());
        move(token, theirs, "PICKED_UP").andExpect(status().isNotFound());
    }

    @Test
    void adminCannotUseDriverEndpoints() throws Exception {
        long id = createOrder("Ravi");
        assign(id, driver);
        String token = bearer(admin);
        mvc.perform(get("/api/driver/orders").header("Authorization", token)).andExpect(status().isForbidden());
        mvc.perform(get("/api/driver/orders/{id}", id).header("Authorization", token))
                .andExpect(status().isForbidden());
        move(token, id, "PICKED_UP").andExpect(status().isForbidden());
    }

    @Test
    void driverMovesOrderStepByStepAndHistoryIsKept() throws Exception {
        long id = createOrder("Ravi");
        assign(id, driver);
        String token = bearer(driver);

        move(token, id, "PICKED_UP").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PICKED_UP"));
        move(token, id, "DELIVERED").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DELIVERED"));

        mvc.perform(get("/api/driver/orders/{id}", id).header("Authorization", token))
                .andExpect(jsonPath("$.history.length()").value(4))
                .andExpect(jsonPath("$.history[1].changedBy").value("admin"))
                .andExpect(jsonPath("$.history[2].fromStatus").value("ASSIGNED"))
                .andExpect(jsonPath("$.history[2].toStatus").value("PICKED_UP"))
                .andExpect(jsonPath("$.history[2].changedBy").value("driver1"))
                .andExpect(jsonPath("$.history[3].toStatus").value("DELIVERED"));
    }

    @Test
    void invalidChangesAreRejectedAndChangeNothing() throws Exception {
        long id = createOrder("Ravi");
        assign(id, driver);
        String token = bearer(driver);

        for (String status : new String[]{"CREATED", "ASSIGNED", "DELIVERED"}) {
            move(token, id, status).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("INVALID_STATUS_CHANGE"));
        }
        move(token, id, "LOST").andExpect(status().isBadRequest());
        assertEquals(OrderStatus.ASSIGNED, orders.findById(id).map(Order::getStatus).orElseThrow());
        assertEquals(2, history.findByOrderIdOrderById(id).size());

        move(token, id, "PICKED_UP").andExpect(status().isOk());
        move(token, id, "PICKED_UP").andExpect(status().isConflict());
        move(token, id, "DELIVERED").andExpect(status().isOk());
        move(token, id, "PICKED_UP").andExpect(status().isConflict());
    }
}
