package tn.esprit.orderpayment.client.dto;

public record ReservationRequest(Long orderId, int quantity) {
}
