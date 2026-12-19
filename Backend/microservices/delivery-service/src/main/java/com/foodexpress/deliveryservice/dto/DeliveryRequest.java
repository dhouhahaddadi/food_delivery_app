package com.foodexpress.deliveryservice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Les adresses ne sont pas envoyées : elles sont relevées auprès de user-service et restaurant-service. */
public record DeliveryRequest(
        @NotNull Long orderId,
        @NotNull Long userId,
        @NotNull Long restaurantId,
        @Positive Integer estimatedMinutes) {
}
