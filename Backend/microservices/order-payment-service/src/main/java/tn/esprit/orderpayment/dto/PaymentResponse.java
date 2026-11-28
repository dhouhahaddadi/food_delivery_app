package tn.esprit.orderpayment.dto;

import tn.esprit.orderpayment.entity.PaymentStatus;

import java.time.LocalDateTime;

public record PaymentResponse(
        Long id,
        Long orderId,
        double amount,
        String method,
        PaymentStatus status,
        LocalDateTime paidAt
) {
}