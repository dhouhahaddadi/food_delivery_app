package tn.esprit.restaurant_service.entity;

import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// Le restaurant est la source de vérité du plat, de son prix standard et de sa disponibilité
@Entity
@Table(
		name = "dish",
		indexes = {
				@Index(name = "idx_dish_category", columnList = "category_id"),
				@Index(name = "idx_dish_available", columnList = "available")
		},
		check = @CheckConstraint(name = "ck_dish_price_positive", constraint = "price >= 0")
)
@Getter
@Setter
@NoArgsConstructor
public class Dish {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "category_id", nullable = false)
	private Category category;

	@Column(nullable = false, length = 120)
	private String name;

	@Column(columnDefinition = "TEXT")
	private String description;

	@Column(nullable = false, precision = 10, scale = 2)
	private BigDecimal price;

	@Column(name = "image_url", length = 255)
	private String imageUrl;

	@Column(nullable = false)
	private boolean available = true;

	// Temps de préparation en minutes
	@Column(name = "preparation_time")
	private Integer preparationTime;

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@UpdateTimestamp
	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	// restaurantId du diagramme de classes : déduit de la hiérarchie (pas de colonne dupliquée)
	public Restaurant getRestaurant() {
		return category.getMenu().getRestaurant();
	}
}
