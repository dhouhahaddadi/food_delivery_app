package com.foodexpress.deliveryservice.messaging;

import com.foodexpress.deliveryservice.config.RabbitMQConfig;
import com.foodexpress.deliveryservice.entity.Delivery;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Publie l'événement DeliveryStatusChanged vers RabbitMQ (destiné à order-payment-service).
 */
@Component
public class DeliveryEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(DeliveryEventPublisher.class);

    private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;
    private final boolean rabbitmqEnabled;
    private final String exchange;

    public DeliveryEventPublisher(ObjectProvider<RabbitTemplate> rabbitTemplateProvider,
                                  @Value("${delivery.rabbitmq.enabled:false}") boolean rabbitmqEnabled,
                                  @Value("${delivery.rabbitmq.exchange:yummygo.events}") String exchange) {
        this.rabbitTemplateProvider = rabbitTemplateProvider;
        this.rabbitmqEnabled = rabbitmqEnabled;
        this.exchange = exchange;
    }

    public void publishStatusChanged(Delivery delivery) {
        RabbitTemplate rabbitTemplate = rabbitTemplateProvider.getIfAvailable();
        if (!rabbitmqEnabled || rabbitTemplate == null) {
            return;
        }
        Map<String, Object> payload = Map.of(
                "deliveryId", delivery.getId(),
                "orderId", delivery.getOrderId(),
                "status", delivery.getStatus().name(),
                "changedAt", Instant.now().toString()
        );
        Map<String, Object> envelope = Map.of(
                "eventId", UUID.randomUUID().toString(),
                "eventType", "DeliveryStatusChanged",
                "occurredAt", Instant.now().toString(),
                "aggregateId", String.valueOf(delivery.getId()),
                "payload", payload
        );
        try {
            rabbitTemplate.convertAndSend(exchange, RabbitMQConfig.ROUTING_KEY_STATUS_CHANGED, envelope);
            log.info("Notification envoyée à RabbitMQ — DeliveryStatusChanged pour deliveryId={} ({})", delivery.getId(), delivery.getStatus());
        } catch (Exception exc) {
            log.warn("Impossible de publier DeliveryStatusChanged (deliveryId={}) : {}", delivery.getId(), exc.getMessage());
        }
    }
}
