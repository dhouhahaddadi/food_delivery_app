package tn.esprit.orderpayment.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.orderpayment.dto.PaymentRequest;
import tn.esprit.orderpayment.dto.PaymentResponse;
import tn.esprit.orderpayment.entity.Order;
import tn.esprit.orderpayment.entity.OrderStatus;
import tn.esprit.orderpayment.entity.Payment;
import tn.esprit.orderpayment.entity.PaymentStatus;
import tn.esprit.orderpayment.exception.ConflictException;
import tn.esprit.orderpayment.exception.ResourceNotFoundException;
import tn.esprit.orderpayment.mapper.PaymentMapper;
import tn.esprit.orderpayment.messaging.OrderEventPublisher;
import tn.esprit.orderpayment.repository.PaymentRepository;

import java.time.LocalDateTime;

@Service
@Transactional
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final OrderService orderService;
    private final OrderEventPublisher eventPublisher;

    public PaymentService(PaymentRepository paymentRepository,
                          OrderService orderService,
                          OrderEventPublisher eventPublisher) {
        this.paymentRepository = paymentRepository;
        this.orderService = orderService;
        this.eventPublisher = eventPublisher;
    }

    // POST /payments : simule le paiement d'une commande confirmée
    public PaymentResponse pay(PaymentRequest request) {
        Order order = orderService.getOrderEntity(request.orderId());

        if (order.getStatus() == OrderStatus.PAID) {
            throw new ConflictException("Order is already paid");
        }
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new ConflictException("Cannot pay a cancelled order");
        }
        if (order.getStatus() != OrderStatus.CONFIRMED) {
            throw new ConflictException("Order must be CONFIRMED before payment");
        }

        boolean success = request.simulateSuccess() == null || request.simulateSuccess();

        // Après un paiement refusé, on réutilise la même ligne : une commande a au plus un paiement
        Payment payment = order.getPayment() != null ? order.getPayment() : new Payment();
        payment.setOrder(order);
        payment.setAmount(order.getTotalAmount());
        payment.setMethod(request.method().trim());

        if (success) {
            payment.setStatus(PaymentStatus.SUCCESS);
            payment.setPaidAt(LocalDateTime.now());
            order.setStatus(OrderStatus.PAID);
        } else {
            payment.setStatus(PaymentStatus.FAILED);
        }

        // Un seul enregistrement : sauver aussi la commande insérait le paiement une deuxième fois (cascade)
        Payment saved = paymentRepository.save(payment);
        order.setPayment(saved);
        if (success) {
            eventPublisher.publishOrderPaid(order);
        } else {
            eventPublisher.publishPaymentFailed(order.getId(), order.getRestaurantId());
        }
        return PaymentMapper.toResponse(saved);
    }

    // GET /payments/{id}
    @Transactional(readOnly = true)
    public PaymentResponse findById(Long id) {
        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payment", id));
        return PaymentMapper.toResponse(payment);
    }
}