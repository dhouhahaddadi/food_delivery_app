package food_waste_service.dto;

import food_waste_service.entity.OfferStatus;
import food_waste_service.entity.WasteOffer;

import java.math.BigDecimal;
import java.time.Instant;

public record OfferResponse(
        Long id, Long restaurantId, Long dishId, BigDecimal originalPrice, BigDecimal discountedPrice,
        int quantityAvailable, int quantitySold, Instant startsAt, Instant expiresAt, OfferStatus status) {

    public static OfferResponse from(WasteOffer o) {
        return new OfferResponse(o.getId(), o.getRestaurantId(), o.getDishId(), o.getOriginalPrice(),
                o.getDiscountedPrice(), o.getQuantityAvailable(), o.getQuantitySold(),
                o.getStartsAt(), o.getExpiresAt(), o.getStatus());
    }
}
