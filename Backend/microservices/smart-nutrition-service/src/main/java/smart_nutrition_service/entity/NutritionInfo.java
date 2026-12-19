package smart_nutrition_service.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "nutrition_info")
@Getter
@Setter
@NoArgsConstructor
public class NutritionInfo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Références logiques vers restaurant-service, sans clé étrangère. Une seule fiche par plat. */
    @Column(name = "dish_id", nullable = false, unique = true)
    private Long dishId;

    @Column(name = "restaurant_id", nullable = false)
    private Long restaurantId;

    @Column(name = "serving_size", length = 50)
    private String servingSize;

    @Column(name = "calories_kcal", nullable = false)
    private Integer caloriesKcal;

    @Column(name = "protein_grams", precision = 8, scale = 2)
    private BigDecimal proteinGrams;

    @Column(name = "carbohydrate_grams", precision = 8, scale = 2)
    private BigDecimal carbohydrateGrams;

    @Column(name = "fat_grams", precision = 8, scale = 2)
    private BigDecimal fatGrams;

    @Column(name = "fiber_grams", precision = 8, scale = 2)
    private BigDecimal fiberGrams;

    @Column(name = "sodium_mg")
    private Integer sodiumMg;

    @Column(length = 255)
    private String source;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 15)
    private VerificationStatus verificationStatus = VerificationStatus.UNVERIFIED;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** Verrou optimiste contre deux modifications simultanées de la même fiche. */
    @Version
    private Long version;
}
