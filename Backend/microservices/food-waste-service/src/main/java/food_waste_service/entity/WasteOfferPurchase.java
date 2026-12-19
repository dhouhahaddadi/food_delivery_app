package food_waste_service.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "waste_offer_purchase",
        indexes = @Index(name = "idx_waste_purchase_order", columnList = "order_id"))
@Getter
@Setter
@NoArgsConstructor
public class WasteOfferPurchase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "offer_id", nullable = false)
    private WasteOffer offer;

    /** Référence logique vers order-payment-service, sans clé étrangère. */
    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(nullable = false)
    private int quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PurchaseStatus status = PurchaseStatus.RESERVED;

    @Column(name = "reserved_at", nullable = false)
    private Instant reservedAt;

    @Column(name = "purchased_at")
    private Instant purchasedAt;
}
