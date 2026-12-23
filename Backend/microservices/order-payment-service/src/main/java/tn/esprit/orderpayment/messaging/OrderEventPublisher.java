package tn.esprit.orderpayment.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tn.esprit.orderpayment.config.RabbitMQConfig;
import tn.esprit.orderpayment.entity.Order;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Publie les événements OrderCreated, OrderPaid, OrderItemPurchased et PaymentFailed sur yummygo.events.
 */
@Component
public class OrderEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(OrderEventPublisher.class);

    private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;
    private final boolean rabbitmqEnabled;
    private final String exchange;

    public OrderEventPublisher(ObjectProvider<RabbitTemplate> rabbitTemplateProvider,
                               @Value("${order-payment.rabbitmq.enabled:false}") boolean rabbitmqEnabled,
                               @Value("${order-payment.rabbitmq.exchange:yummygo.events}") String exchange) {
        this.rabbitTemplateProvider = rabbitTemplateProvider;
        this.rabbitmqEnabled = rabbitmqEnabled;
        this.exchange = exchange;
    }

    public void publishOrderCreated(Order order) {
        publish("OrderCreated", order.getId(), RabbitMQConfig.ROUTING_KEY_ORDER_CREATED, orderPayload(order));
    }

    public void publishOrderPaid(Order order) {
        Map<String, Object> payload = orderPayload(order);
        publish("OrderPaid", order.getId(), RabbitMQConfig.ROUTING_KEY_ORDER_PAID, payload);
        publish("OrderItemPurchased", order.getId(), RabbitMQConfig.ROUTING_KEY_ORDER_ITEM_PURCHASED, payload);
    }

    public void publishPaymentFailed(Long orderId, Long restaurantId) {
        Map<String, Object> payload = Map.of(
                "orderId", orderId,
                "restaurantId", restaurantId
        );
        publish("PaymentFailed", orderId, RabbitMQConfig.ROUTING_KEY_PAYMENT_FAILED, payload);
    }

    private Map<String, Object> orderPayload(Order order) {
        List<Map<String, Object>> items = order.getItems().stream()
                .map(i -> Map.<String, Object>of(
                        "dishId", i.getDishId(),
                        "quantity", i.getQuantity(),
                        "offerId", i.getOfferId() != null ? i.getOfferId() : 0L
                ))
                .toList();
        return Map.of(
                "orderId", order.getId(),
                "userId", order.getUserId(),
                "restaurantId", order.getRestaurantId(),
                "totalAmount", order.getTotalAmount(),
                "items", items
        );
    }

    private void publish(String eventType, Long aggregateId, String routingKey, Map<String, Object> payload) {
        RabbitTemplate rabbitTemplate = rabbitTemplateProvider.getIfAvailable();
        if (!rabbitmqEnabled || rabbitTemplate == null) {
            return;
        }
        Map<String, Object> envelope = Map.of(
                "eventId", UUID.randomUUID().toString(),
                "eventType", eventType,
                "occurredAt", Instant.now().toString(),
                "aggregateId", String.valueOf(aggregateId),
                "payload", payload
        );
        try {
            rabbitTemplate.convertAndSend(exchange, routingKey, envelope);
            log.info("Notification envoyée à RabbitMQ — {} (routingKey={}) pour orderId={}", eventType, routingKey, aggregateId);
        } catch (Exception exc) {
            log.warn("Impossible de publier {} (orderId={}) : {}", eventType, aggregateId, exc.getMessage());
        }
    }
}
