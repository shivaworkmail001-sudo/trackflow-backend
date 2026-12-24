package com.trackflow.entity;

public enum OrderStatus {
    CREATED, ASSIGNED, PICKED_UP, DELIVERED;

    /** Status only moves one step forward. */
    public boolean canMoveTo(OrderStatus next) {
        return next.ordinal() == ordinal() + 1;
    }
}
