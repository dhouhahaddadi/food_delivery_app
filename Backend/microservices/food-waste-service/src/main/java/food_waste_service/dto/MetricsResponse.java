package food_waste_service.dto;

import food_waste_service.entity.WasteMetrics;

import java.time.LocalDate;

public record MetricsResponse(
        Long restaurantId, LocalDate period, int offeredQuantity, int soldQuantity, int expiredQuantity) {

    public static MetricsResponse from(WasteMetrics m) {
        return new MetricsResponse(m.getRestaurantId(), m.getPeriod(), m.getOfferedQuantity(),
                m.getSoldQuantity(), m.getExpiredQuantity());
    }
}
