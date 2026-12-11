package com.testpilot.samples.inventory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Product entity with inventory tracking.
 * Contains intentional bugs for testing.
 */
public class Product {

    private final String id;
    private final String sku;
    private final String name;
    private String description;
    private final String category;
    private BigDecimal price;
    private int quantity;
    private int reservedQuantity;
    private final int reorderLevel;
    private final int maxStockLevel;
    private final LocalDate expiryDate;
    private boolean active;
    private final BigDecimal cost;
    private BigDecimal discountPercent;

    public Product(String sku, String name, String category, BigDecimal price, BigDecimal cost,
                   int initialQuantity, int reorderLevel, int maxStockLevel) {
        this.id = UUID.randomUUID().toString();
        this.sku = Objects.requireNonNull(sku, "SKU cannot be null").trim().toUpperCase();
        this.name = Objects.requireNonNull(name, "Name cannot be null").trim();
        this.category = category != null ? category.trim() : "GENERAL";
        this.price = Objects.requireNonNull(price, "Price cannot be null");
        this.cost = Objects.requireNonNull(cost, "Cost cannot be null");
        if (this.price.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Price cannot be negative");
        }
        if (this.cost.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Cost cannot be negative");
        }
        this.quantity = Math.max(0, initialQuantity);
        this.reservedQuantity = 0;
        this.reorderLevel = Math.max(0, reorderLevel);
        this.maxStockLevel = Math.max(this.reorderLevel, maxStockLevel);
        this.expiryDate = null;
        this.active = true;
        this.discountPercent = BigDecimal.ZERO;
    }

    public String getId() { return id; }
    public String getSku() { return sku; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getCategory() { return category; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) {
        if (price == null || price.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Price cannot be negative");
        }
        this.price = price;
    }
    public int getQuantity() { return quantity; }
    public int getAvailableQuantity() { return quantity - reservedQuantity; }
    public int getReservedQuantity() { return reservedQuantity; }
    public int getReorderLevel() { return reorderLevel; }
    public int getMaxStockLevel() { return maxStockLevel; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public boolean isActive() { return active; }
    public BigDecimal getCost() { return cost; }
    public BigDecimal getDiscountPercent() { return discountPercent; }
    public void setDiscountPercent(BigDecimal discountPercent) {
        if (discountPercent == null || discountPercent.compareTo(BigDecimal.ZERO) < 0
                || discountPercent.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("Discount must be between 0 and 100");
        }
        this.discountPercent = discountPercent;
    }

    public BigDecimal getDiscountedPrice() {
        if (discountPercent.compareTo(BigDecimal.ZERO) == 0) {
            return price;
        }
        return price.multiply(BigDecimal.ONE.subtract(discountPercent.divide(new BigDecimal("100"))))
                .setScale(2, BigDecimal.ROUND_HALF_UP);
    }

    public BigDecimal getProfitMargin() {
        if (cost.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return price.subtract(cost).divide(cost, 4, BigDecimal.ROUND_HALF_UP)
                .multiply(new BigDecimal("100"));
    }

    public void receiveStock(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive");
        }
        if (!active) {
            throw new IllegalStateException("Cannot receive stock for inactive product");
        }
        int newQuantity = this.quantity + quantity;
        if (newQuantity > maxStockLevel) {
            // BUG: Silently caps instead of throwing or allowing overflow
            this.quantity = maxStockLevel;
        } else {
            this.quantity = newQuantity;
        }
    }

    public void reserveStock(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive");
        }
        int available = getAvailableQuantity();
        if (quantity > available) {
            throw new InsufficientStockException("Insufficient stock. Available: " + available);
        }
        this.reservedQuantity += quantity;
    }

    public void releaseReservation(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive");
        }
        if (quantity > reservedQuantity) {
            throw new IllegalArgumentException("Cannot release more than reserved");
        }
        this.reservedQuantity -= quantity;
    }

    public void fulfillReservation(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive");
        }
        if (quantity > reservedQuantity) {
            throw new IllegalArgumentException("Cannot fulfill more than reserved");
        }
        this.reservedQuantity -= quantity;
        this.quantity -= quantity;
    }

    public boolean isLowStock() {
        return getAvailableQuantity() <= reorderLevel;
    }

    public boolean isOverstocked() {
        return quantity > maxStockLevel;
    }

    public boolean isExpired() {
        return expiryDate != null && expiryDate.isBefore(LocalDate.now());
    }

    public void deactivate() { this.active = false; }
    public void activate() { this.active = true; }

    public static class InsufficientStockException extends RuntimeException {
        public InsufficientStockException(String message) { super(message); }
    }
}