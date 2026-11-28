package tn.esprit.orderpayment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record PaymentRequest(

        @NotNull(message = "orderId is required")
        Long orderId,

        @NotBlank(message = "method is required")
        String method,

        Boolean simulateSuccess
) {
}