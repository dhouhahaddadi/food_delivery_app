package tn.esprit.restaurant_service.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Racine de la hiérarchie : restaurant -> menu -> catégorie -> plat
@Entity
@Table(name = "restaurant")
@Getter
@Setter
@NoArgsConstructor
public class Restaurant {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	// Référence l'utilisateur du User Service : simple identifiant, aucune clé étrangère entre services
	@Column(name = "owner_id", nullable = false)
	private UUID ownerId;

	@Column(nullable = false, length = 120)
	private String name;

	@Column(columnDefinition = "TEXT")
	private String description;

	@Column(name = "cuisine_type", length = 60)
	private String cuisineType;

	@Column(length = 30)
	private String phone;

	@Column(nullable = false, length = 255)
	private String address;

	@Column(nullable = false, length = 80)
	private String city;

	private Double latitude;

	private Double longitude;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private RestaurantStatus status = RestaurantStatus.ACTIVE;

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@OneToMany(mappedBy = "restaurant", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("id")
	private List<Menu> menus = new ArrayList<>();

	@OneToMany(mappedBy = "restaurant", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("dayOfWeek")
	private List<OpeningHours> openingHours = new ArrayList<>();

	public void addMenu(Menu menu) {
		menu.setRestaurant(this);
		menus.add(menu);
	}

	public void addOpeningHours(OpeningHours hours) {
		hours.setRestaurant(this);
		openingHours.add(hours);
	}
}
