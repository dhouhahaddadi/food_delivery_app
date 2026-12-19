package food_waste_service.dto;

import food_waste_service.entity.PurchaseStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record ReservationResponse(
        Long reservationId, Long offerId, Long orderId, int quantity,
        BigDecimal discountedPrice, PurchaseStatus status, Instant reservedAt) {
}
