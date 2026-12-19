package smart_nutrition_service.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "dish_allergen",
        uniqueConstraints = @UniqueConstraint(columnNames = {"dish_id", "allergen_id"}))
@Getter
@NoArgsConstructor
public class DishAllergen {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Référence logique vers restaurant-service, sans clé étrangère. */
    @Column(name = "dish_id", nullable = false)
    private Long dishId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "allergen_id", nullable = false)
    private Allergen allergen;

    @Enumerated(EnumType.STRING)
    @Column(name = "presence_level", nullable = false, length = 15)
    private PresenceLevel presenceLevel;

    @Column(length = 255)
    private String note;

    public DishAllergen(Long dishId, Allergen allergen, PresenceLevel presenceLevel, String note) {
        this.dishId = dishId;
        this.allergen = allergen;
        this.presenceLevel = presenceLevel;
        this.note = note;
    }
}
