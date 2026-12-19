package tn.esprit.orderpayment.client.dto;

import java.util.List;

public record CheckAvailabilityRequest(Long restaurantId, List<Long> dishIds) {
}
