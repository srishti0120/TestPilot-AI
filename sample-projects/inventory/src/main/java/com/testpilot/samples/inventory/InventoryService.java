package com.testpilot.samples.inventory;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Inventory management service.
 * Contains intentional bugs for testing.
 */
public class InventoryService {

    private final Map<String, Product> products = new ConcurrentHashMap<>();
    private final Map<String, List<StockMovement>> movements = new ConcurrentHashMap<>();

    public Product addProduct(Product product) {
        if (products.containsKey(product.getSku())) {
            throw new IllegalStateException("Product with SKU already exists: " + product.getSku());
        }
        products.put(product.getSku(), product);
        movements.put(product.getSku(), new ArrayList<>());
        return product;
    }

    public Product getProduct(String sku) {
        return products.get(sku.toUpperCase());
    }

    public void removeProduct(String sku) {
        products.remove(sku.toUpperCase());
        movements.remove(sku.toUpperCase());
    }

    public List<Product> getAllProducts() {
        return new ArrayList<>(products.values());
    }

    public List<Product> getActiveProducts() {
        return products.values().stream()
                .filter(Product::isActive)
                .collect(Collectors.toList());
    }

    public List<Product> getProductsByCategory(String category) {
        return products.values().stream()
                .filter(p -> category.equalsIgnoreCase(p.getCategory()))
                .collect(Collectors.toList());
    }

    public List<Product> getLowStockProducts() {
        return products.values().stream()
                .filter(Product::isLowStock)
                .collect(Collectors.toList());
    }

    public List<Product> getOverstockedProducts() {
        return products.values().stream()
                .filter(Product::isOverstocked)
                .collect(Collectors.toList());
    }

    public List<Product> getExpiredProducts() {
        return products.values().stream()
                .filter(Product::isExpired)
                .collect(Collectors.toList());
    }

    public void receiveStock(String sku, int quantity) {
        Product product = getProduct(sku);
        if (product == null) {
            throw new IllegalArgumentException("Product not found: " + sku);
        }
        int oldQuantity = product.getQuantity();
        product.receiveStock(quantity);
        recordMovement(sku, MovementType.RECEIPT, quantity, oldQuantity, product.getQuantity());
    }

    public void reserveStock(String sku, int quantity) {
        Product product = getProduct(sku);
        if (product == null) {
            throw new IllegalArgumentException("Product not found: " + sku);
        }
        product.reserveStock(quantity);
    }

    public void releaseReservation(String sku, int quantity) {
        Product product = getProduct(sku);
        if (product == null) {
            throw new IllegalArgumentException("Product not found: " + sku);
        }
        product.releaseReservation(quantity);
    }

    public void fulfillOrder(String sku, int quantity) {
        Product product = getProduct(sku);
        if (product == null) {
            throw new IllegalArgumentException("Product not found: " + sku);
        }
        int oldQuantity = product.getQuantity();
        product.fulfillReservation(quantity);
        recordMovement(sku, MovementType.SHIPMENT, -quantity, oldQuantity, product.getQuantity());
    }

    public void adjustStock(String sku, int newQuantity, String reason) {
        Product product = getProduct(sku);
        if (product == null) {
            throw new IllegalArgumentException("Product not found: " + sku);
        }
        if (newQuantity < 0) {
            throw new IllegalArgumentException("Quantity cannot be negative");
        }
        int oldQuantity = product.getQuantity();
        // BUG: Direct field access - should use proper methods
        try {
            java.lang.reflect.Field field = Product.class.getDeclaredField("quantity");
            field.setAccessible(true);
            field.set(product, newQuantity);
        } catch (Exception e) {
            throw new RuntimeException("Failed to adjust stock", e);
        }
        recordMovement(sku, MovementType.ADJUSTMENT, newQuantity - oldQuantity, oldQuantity, newQuantity);
    }

    /**
     * Calculates total inventory value.
     * BUG: Includes inactive products.
     */
    public BigDecimal getTotalInventoryValue() {
        BigDecimal total = BigDecimal.ZERO;
        for (Product product : products.values()) {
            total = total.add(product.getPrice().multiply(new BigDecimal(product.getQuantity())));
        }
        return total;
    }

    /**
     * Calculates total inventory cost.
     * BUG: Uses current cost, not weighted average cost.
     */
    public BigDecimal getTotalInventoryCost() {
        BigDecimal total = BigDecimal.ZERO;
        for (Product product : products.values()) {
            total = total.add(product.getCost().multiply(new BigDecimal(product.getQuantity())));
        }
        return total;
    }

    public BigDecimal getTotalProfit() {
        return getTotalInventoryValue().subtract(getTotalInventoryCost());
    }

    public Map<String, BigDecimal> getCategoryValues() {
        Map<String, BigDecimal> result = new HashMap<>();
        for (Product product : products.values()) {
            String cat = product.getCategory();
            BigDecimal value = product.getPrice().multiply(new BigDecimal(product.getQuantity()));
            result.merge(cat, value, BigDecimal::add);
        }
        return result;
    }

    public List<StockMovement> getMovements(String sku) {
        return new ArrayList<>(movements.getOrDefault(sku.toUpperCase(), Collections.emptyList()));
    }

    private void recordMovement(String sku, MovementType type, int quantityChange,
                                int oldQuantity, int newQuantity) {
        StockMovement movement = new StockMovement(
                sku.toUpperCase(), type, quantityChange, oldQuantity, newQuantity
        );
        movements.computeIfAbsent(sku.toUpperCase(), k -> new ArrayList<>()).add(movement);
    }

    public enum MovementType {
        RECEIPT, SHIPMENT, ADJUSTMENT, TRANSFER_IN, TRANSFER_OUT, RETURN, DAMAGE
    }

    public static class StockMovement {
        private final String sku;
        private final MovementType type;
        private final int quantityChange;
        private final int oldQuantity;
        private final int newQuantity;
        private final Date timestamp;

        public StockMovement(String sku, MovementType type, int quantityChange,
                             int oldQuantity, int newQuantity) {
            this.sku = sku;
            this.type = type;
            this.quantityChange = quantityChange;
            this.oldQuantity = oldQuantity;
            this.newQuantity = newQuantity;
            this.timestamp = new Date();
        }

        public String getSku() { return sku; }
        public MovementType getType() { return type; }
        public int getQuantityChange() { return quantityChange; }
        public int getOldQuantity() { return oldQuantity; }
        public int getNewQuantity() { return newQuantity; }
        public Date getTimestamp() { return timestamp; }
    }
}