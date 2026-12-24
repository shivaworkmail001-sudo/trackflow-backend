package com.trackflow.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Entity
@Table(name = "products")
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String sku;
    private String name;
    private String description;
    private String unit;
    private boolean active;
    private Instant createdAt;
    private Instant updatedAt;
    @Version
    private long version;

    protected Product() {
    }

    public Product(String sku, String name, String description, String unit) {
        this.sku = sku;
        this.name = name;
        this.description = description;
        this.unit = unit;
        this.active = true;
        this.createdAt = now();
        this.updatedAt = createdAt;
    }

    public void update(String name, String description, String unit, boolean active) {
        this.name = name;
        this.description = description;
        this.unit = unit;
        this.active = active;
        this.updatedAt = now();
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public Long getId() { return id; }
    public String getSku() { return sku; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getUnit() { return unit; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
