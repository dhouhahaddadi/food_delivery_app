package tn.esprit.orderpayment.client.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record OfferDto(Long id, Long restaurantId, Long dishId, BigDecimal discountedPrice,
                       int quantityAvailable, Instant startsAt, Instant expiresAt, String status) {
}
