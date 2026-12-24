package com.trackflow.entity;

public enum PaymentStatus {
    /** The payment window was opened. The money has not been confirmed. */
    CREATED,
    /** The gateway's signature was checked and the order is paid. */
    PAID
}
