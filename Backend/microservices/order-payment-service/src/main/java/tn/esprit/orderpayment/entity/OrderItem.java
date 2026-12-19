package tn.esprit.orderpayment.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "order_item")
public class OrderItem {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long dishId;       // identifiant du plat (Restaurant Service)
	private Long offerId;      // offre anti-gaspillage (Food Waste), null au prix normal
	private int quantity;
	private double unitPrice;  // prix figé au moment de l'ajout

	// Clé étrangère order_id vers orders
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "order_id")
	private Order order;

	public OrderItem() {
	}

	public Long getId() { return id; }
	public void setId(Long id) { this.id = id; }

	public Long getDishId() { return dishId; }
	public void setDishId(Long dishId) { this.dishId = dishId; }

	public Long getOfferId() { return offerId; }
	public void setOfferId(Long offerId) { this.offerId = offerId; }

	public int getQuantity() { return quantity; }
	public void setQuantity(int quantity) { this.quantity = quantity; }

	public double getUnitPrice() { return unitPrice; }
	public void setUnitPrice(double unitPrice) { this.unitPrice = unitPrice; }

	public Order getOrder() { return order; }
	public void setOrder(Order order) { this.order = order; }
}
