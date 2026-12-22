package com.solveda.catalogueservice.model;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Represents a price entry for a product.
 * <p>
 * This entity tracks the price of a product in a specific currency over a validity window.
 * It follows a DDD-style design where {@code productId} is a reference to the Product aggregate
 * but not a direct JPA association.
 * </p>
 */
@Entity
@Table(name = "product_prices")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class ProductPrice {

    /* =========================
       Identity
       ========================= */

    /** Unique identifier of the price entry. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    @ToString.Include
    private Long id;

    @Version
    private Long version;

    /* =========================
       References (cross-aggregate)
       ========================= */

    /** Product ID that this price belongs to (aggregate reference). */
    @Column(name = "product_id", nullable = false)
    @ToString.Include
    private Long productId;

    /* =========================
       Value
       ========================= */

    /** Currency code (ISO 4217, e.g., USD, INR). */
    @Enumerated(EnumType.STRING)
    @Column(length = 3, nullable = false)
    @ToString.Include
    private Currency currency;

    /** Price amount in the given currency, must be positive. */
    @Column(precision = 19, scale = 4, nullable = false)
    @ToString.Include
    private BigDecimal amount;

    /* =========================
       Validity window
       ========================= */

    /** Timestamp when this price becomes valid. */
    @Column(name = "valid_from", nullable = false)
    private Instant validFrom;

    /** Timestamp when this price expires. Null if still active. */
    @Column(name = "valid_to")
    private Instant validTo;


    /* =========================
       Factory Method
       ========================= */
    /**
     * Creates a new {@link ProductPrice} instance for the given product.
     * <p>
     * This factory method enforces domain-level validation rules:
     * <ul>
     *   <li>{@code productId} must not be null</li>
     *   <li>{@code currency} must not be null</li>
     *   <li>{@code amount} must be greater than zero</li>
     * </ul>
     *
     * <p>
     * The created price will have its {@code validFrom} timestamp automatically set
     * to the current system time ({@link Instant#now()}).
     *
     * @param productId the unique identifier of the product for which this price is created
     * @param currency  the currency of the price (example: INR, USD)
     * @param amount    the monetary value of the product price (must be positive)
     *
     * @return a newly created {@link ProductPrice} object with validated values
     *
     * @throws IllegalArgumentException if {@code productId} is null
     * @throws IllegalArgumentException if {@code currency} is null
     * @throws IllegalArgumentException if {@code amount} is null or less than or equal to zero
     */
    public static ProductPrice create(
            Long productId,
            Currency currency,
            BigDecimal amount
    ) {
        if (productId == null) {
            throw new IllegalArgumentException("ProductId must be provided");
        }

        if (currency == null) {
            throw new IllegalArgumentException("Currency must not be null");
        }

        if (amount == null || amount.signum() <= 0 || amount.scale() > 4 || (long) amount.precision() - amount.scale() > 15) {
            throw new IllegalArgumentException("Price must be positive and fit DECIMAL(19,4)");
        }

        ProductPrice price = new ProductPrice();
        price.productId = productId;
        price.currency = currency;
        price.amount = amount;
        price.validFrom = Instant.now();

        return price;
    }


    /* =========================
       Domain Behavior
       ========================= */

    /**
     * Expires this price by setting {@code validTo} to current timestamp.
     * <p>Idempotent: calling multiple times has the same effect as calling once.</p>
     */
    public void expire() {
        if (this.validTo != null) {
            return; // idempotent
        }
        this.validTo = Instant.now();
    }

    /**
     * Checks if this price is currently active (valid at the present moment).
     *
     * @return true if current time is within validity window
     */
    public boolean isActiveNow() {
        return isActiveAt(Instant.now());
    }

    /**
     * Checks if this price is active at the given moment.
     *
     * @param moment timestamp to check, must not be null
     * @return true if {@code moment} is between validFrom (inclusive) and validTo (exclusive)
     * @throws IllegalArgumentException if moment is null
     */
    public boolean isActiveAt(Instant moment) {
        if (moment == null) {
            throw new IllegalArgumentException("Moment must not be null");
        }
        return !moment.isBefore(validFrom)
                && (validTo == null || moment.isBefore(validTo));
    }
}