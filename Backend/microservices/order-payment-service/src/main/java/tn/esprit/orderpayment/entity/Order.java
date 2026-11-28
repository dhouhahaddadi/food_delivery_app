package tn.esprit.orderpayment.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders") // "order" est un mot réservé en SQL
public class Order {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	// Identifiants des autres services : aucune clé étrangère entre bases
	private Long userId;
	private Long restaurantId;

	private double totalAmount;

	@Enumerated(EnumType.STRING)
	private OrderStatus status = OrderStatus.CART; // un panier = commande au statut CART

	private LocalDateTime createdAt = LocalDateTime.now();

	// Une commande contient 1..* lignes
	@OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
	private List<OrderItem> items = new ArrayList<>();

	// Une commande est réglée par 0..1 paiement
	@OneToOne(mappedBy = "order", cascade = CascadeType.ALL)
	private Payment payment;

	public Order() {
	}

	public Order(Long userId, Long restaurantId) {
		this.userId = userId;
		this.restaurantId = restaurantId;
	}

	/** Ajoute une ligne en gardant les deux côtés de la relation synchronisés. */
	public void addItem(OrderItem item) {
		items.add(item);
		item.setOrder(this);
	}

	public Long getId() { return id; }
	public void setId(Long id) { this.id = id; }

	public Long getUserId() { return userId; }
	public void setUserId(Long userId) { this.userId = userId; }

	public Long getRestaurantId() { return restaurantId; }
	public void setRestaurantId(Long restaurantId) { this.restaurantId = restaurantId; }

	public double getTotalAmount() { return totalAmount; }
	public void setTotalAmount(double totalAmount) { this.totalAmount = totalAmount; }

	public OrderStatus getStatus() { return status; }
	public void setStatus(OrderStatus status) { this.status = status; }

	public LocalDateTime getCreatedAt() { return createdAt; }
	public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

	public List<OrderItem> getItems() { return items; }
	public void setItems(List<OrderItem> items) { this.items = items; }

	public Payment getPayment() { return payment; }
	public void setPayment(Payment payment) { this.payment = payment; }
}
