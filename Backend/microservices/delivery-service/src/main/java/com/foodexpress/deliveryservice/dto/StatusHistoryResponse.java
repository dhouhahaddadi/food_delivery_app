package com.foodexpress.deliveryservice.dto;

import com.foodexpress.deliveryservice.entity.DeliveryStatus;
import com.foodexpress.deliveryservice.entity.DeliveryStatusHistory;

import java.time.LocalDateTime;

public record StatusHistoryResponse(DeliveryStatus status, LocalDateTime changedAt, String note) {

    public static StatusHistoryResponse from(DeliveryStatusHistory h) {
        return new StatusHistoryResponse(h.getStatus(), h.getChangedAt(), h.getNote());
    }
}
