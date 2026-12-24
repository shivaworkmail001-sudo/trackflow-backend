package com.trackflow.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Entity
@Table(name = "orders")
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String orderNumber;
    private String customerName;
    private String customerPhone;
    private String pickupAddress;
    private String deliveryAddress;
    private String itemDescription;
    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)")
    private OrderStatus status;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "driver_id")
    private User driver;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by")
    private User createdBy;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private Product product;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rate_sheet_id")
    private RateSheet rateSheet;
    private Integer quantity;
    private BigDecimal unitRate;
    private BigDecimal totalAmount;
    private boolean paid;
    private Instant paidAt;
    private Instant createdAt;
    private Instant updatedAt;
    @Version
    private long version;

    protected Order() {
    }

    public Order(String orderNumber, String customerName, String customerPhone, String pickupAddress,
                 String deliveryAddress, String itemDescription, User createdBy) {
        this.orderNumber = orderNumber;
        this.customerName = customerName;
        this.customerPhone = customerPhone;
        this.pickupAddress = pickupAddress;
        this.deliveryAddress = deliveryAddress;
        this.itemDescription = itemDescription;
        this.createdBy = createdBy;
        this.status = OrderStatus.CREATED;
        this.createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        this.updatedAt = createdAt;
    }

    /** Sells a quantity of a product at the rate of the given rate sheet. The price is copied, so later rate changes do not touch this order. */
    public void sell(Product product, RateSheet rateSheet, int quantity) {
        this.product = product;
        this.rateSheet = rateSheet;
        this.quantity = quantity;
        this.unitRate = rateSheet.getRate();
        this.totalAmount = rateSheet.getRate().multiply(BigDecimal.valueOf(quantity));
    }

    public void markPaid() {
        this.paid = true;
        this.paidAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        this.updatedAt = paidAt;
    }

    public void assignTo(User driver) {
        this.driver = driver;
        moveTo(OrderStatus.ASSIGNED);
    }

    public void moveTo(OrderStatus next) {
        this.status = next;
        this.updatedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public Long getId() { return id; }
    public String getOrderNumber() { return orderNumber; }
    public String getCustomerName() { return customerName; }
    public String getCustomerPhone() { return customerPhone; }
    public String getPickupAddress() { return pickupAddress; }
    public String getDeliveryAddress() { return deliveryAddress; }
    public String getItemDescription() { return itemDescription; }
    public OrderStatus getStatus() { return status; }
    public User getDriver() { return driver; }
    public Product getProduct() { return product; }
    public Integer getQuantity() { return quantity; }
    public BigDecimal getUnitRate() { return unitRate; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public boolean isPaid() { return paid; }
    public Instant getPaidAt() { return paidAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
