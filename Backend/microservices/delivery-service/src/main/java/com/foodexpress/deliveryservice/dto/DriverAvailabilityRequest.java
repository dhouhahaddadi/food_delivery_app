package com.foodexpress.deliveryservice.dto;

import jakarta.validation.constraints.NotNull;

public record DriverAvailabilityRequest(@NotNull Boolean available) {
}
