package food_waste_service.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "waste_offer", indexes = {
        @Index(name = "idx_waste_offer_status", columnList = "status"),
        @Index(name = "idx_waste_offer_expires_at", columnList = "expires_at")})
@Getter
@Setter
@NoArgsConstructor
public class WasteOffer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Références logiques vers restaurant-service, sans clé étrangère. */
    @Column(name = "restaurant_id", nullable = false)
    private Long restaurantId;

    @Column(name = "dish_id", nullable = false)
    private Long dishId;

    /** Copie du prix normal du plat à la création de l'offre. */
    @Column(name = "original_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal originalPrice;

    @Column(name = "discounted_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal discountedPrice;

    /** Quantité encore réservable : décrémentée dès la réservation. */
    @Column(name = "quantity_available", nullable = false)
    private int quantityAvailable;

    @Column(name = "quantity_sold", nullable = false)
    private int quantitySold;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private OfferStatus status = OfferStatus.ACTIVE;

    /** Verrou optimiste : deux réservations simultanées ne peuvent pas survendre l'offre. */
    @Version
    private Long version;
}
