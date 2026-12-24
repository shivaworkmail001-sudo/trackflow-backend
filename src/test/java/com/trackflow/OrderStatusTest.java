package com.trackflow;

import com.trackflow.entity.OrderStatus;
import org.junit.jupiter.api.Test;

import static com.trackflow.entity.OrderStatus.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class OrderStatusTest {

    @Test
    void onlyTheNextStepIsAllowed() {
        for (OrderStatus from : values()) {
            for (OrderStatus to : values()) {
                boolean expected = (from == CREATED && to == ASSIGNED)
                        || (from == ASSIGNED && to == PICKED_UP)
                        || (from == PICKED_UP && to == DELIVERED);
                assertEquals(expected, from.canMoveTo(to), from + " -> " + to);
            }
        }
    }
}
