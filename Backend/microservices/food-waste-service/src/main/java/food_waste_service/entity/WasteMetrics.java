package food_waste_service.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/** Indicateurs d'invendus d'un restaurant, une ligne par jour. */
@Entity
@Table(name = "waste_metrics",
        uniqueConstraints = @UniqueConstraint(columnNames = {"restaurant_id", "period"}))
@Getter
@Setter
@NoArgsConstructor
public class WasteMetrics {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "restaurant_id", nullable = false)
    private Long restaurantId;

    @Column(nullable = false)
    private LocalDate period;

    @Column(name = "offered_quantity", nullable = false)
    private int offeredQuantity;

    @Column(name = "sold_quantity", nullable = false)
    private int soldQuantity;

    @Column(name = "expired_quantity", nullable = false)
    private int expiredQuantity;

    public WasteMetrics(Long restaurantId, LocalDate period) {
        this.restaurantId = restaurantId;
        this.period = period;
    }
}
