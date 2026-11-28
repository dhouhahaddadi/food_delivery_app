package tn.esprit.orderpayment.mapper;

import tn.esprit.orderpayment.dto.PaymentResponse;
import tn.esprit.orderpayment.entity.Payment;

public final class PaymentMapper {

    private PaymentMapper() {
    }

    public static PaymentResponse toResponse(Payment payment) {
        return new PaymentResponse(
                payment.getId(),
                payment.getOrder() != null ? payment.getOrder().getId() : null,
                payment.getAmount(),
                payment.getMethod(),
                payment.getStatus(),
                payment.getPaidAt()
        );
    }
}