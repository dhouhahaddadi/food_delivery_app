package com.foodexpress.deliveryservice.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** Une ligne par changement de statut d'une livraison. */
@Entity
@Table(name = "delivery_status_history")
@Getter
@NoArgsConstructor
public class DeliveryStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "delivery_id", nullable = false)
    private Delivery delivery;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DeliveryStatus status;

    @Column(name = "changed_at", nullable = false)
    private LocalDateTime changedAt = LocalDateTime.now();

    @Column(length = 255)
    private String note;

    public DeliveryStatusHistory(Delivery delivery, String note) {
        this.delivery = delivery;
        this.status = delivery.getStatus();
        this.note = note;
    }
}
