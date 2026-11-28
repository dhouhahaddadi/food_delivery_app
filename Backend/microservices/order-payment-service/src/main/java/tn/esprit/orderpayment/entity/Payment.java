package tn.esprit.orderpayment.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "payment")
public class Payment {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private double amount;
	private String method; // paiement simulé : aucune donnée de carte stockée

	@Enumerated(EnumType.STRING)
	private PaymentStatus status;

	private LocalDateTime paidAt;

	// Clé étrangère order_id vers orders (un seul paiement par commande)
	@OneToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "order_id", unique = true)
	private Order order;

	public Payment() {
	}

	public Long getId() { return id; }
	public void setId(Long id) { this.id = id; }

	public double getAmount() { return amount; }
	public void setAmount(double amount) { this.amount = amount; }

	public String getMethod() { return method; }
	public void setMethod(String method) { this.method = method; }

	public PaymentStatus getStatus() { return status; }
	public void setStatus(PaymentStatus status) { this.status = status; }

	public LocalDateTime getPaidAt() { return paidAt; }
	public void setPaidAt(LocalDateTime paidAt) { this.paidAt = paidAt; }

	public Order getOrder() { return order; }
	public void setOrder(Order order) { this.order = order; }
}
