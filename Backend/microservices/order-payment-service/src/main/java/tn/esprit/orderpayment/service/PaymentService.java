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
import tn.esprit.orderpayment.repository.OrderRepository;
import tn.esprit.orderpayment.repository.PaymentRepository;

import java.time.LocalDateTime;

@Service
@Transactional
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final OrderService orderService;

    public PaymentService(PaymentRepository paymentRepository,
                          OrderRepository orderRepository,
                          OrderService orderService) {
        this.paymentRepository = paymentRepository;
        this.orderRepository = orderRepository;
        this.orderService = orderService;
    }

    // POST /payments : simule le paiement d'une commande confirmée
    public PaymentResponse pay(PaymentRequest request) {
        Order order = orderService.getOrderEntity(request.orderId());

        if (order.getStatus() == OrderStatus.PAID || order.getPayment() != null) {
            throw new ConflictException("Order is already paid");
        }
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new ConflictException("Cannot pay a cancelled order");
        }
        if (order.getStatus() != OrderStatus.CONFIRMED) {
            throw new ConflictException("Order must be CONFIRMED before payment");
        }

        boolean success = request.simulateSuccess() == null || request.simulateSuccess();

        Payment payment = new Payment();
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

        order.setPayment(payment);
        Payment savedPayment = paymentRepository.save(payment);
        orderRepository.save(order);

        return PaymentMapper.toResponse(savedPayment);
    }

    // GET /payments/{id}
    @Transactional(readOnly = true)
    public PaymentResponse findById(Long id) {
        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payment", id));
        return PaymentMapper.toResponse(payment);
    }
}