package com.trackflow.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Entity
@Table(name = "rate_sheets")
public class RateSheet {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id")
    private Product product;
    private BigDecimal rate;
    private LocalDate validFrom;
    private LocalDate validTo;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by")
    private User createdBy;
    private Instant createdAt;
    private Instant updatedAt;

    protected RateSheet() {
    }

    public RateSheet(Product product, BigDecimal rate, LocalDate validFrom, LocalDate validTo, User createdBy) {
        this.product = product;
        this.rate = rate;
        this.validFrom = validFrom;
        this.validTo = validTo;
        this.createdBy = createdBy;
        this.createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        this.updatedAt = createdAt;
    }

    public void change(BigDecimal rate, LocalDate validFrom, LocalDate validTo) {
        this.rate = rate;
        this.validFrom = validFrom;
        this.validTo = validTo;
        this.updatedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public RateStatus statusOn(LocalDate today) {
        return RateStatus.of(validFrom, validTo, today);
    }

    public Long getId() { return id; }
    public Product getProduct() { return product; }
    public BigDecimal getRate() { return rate; }
    public LocalDate getValidFrom() { return validFrom; }
    public LocalDate getValidTo() { return validTo; }
    public User getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
}
