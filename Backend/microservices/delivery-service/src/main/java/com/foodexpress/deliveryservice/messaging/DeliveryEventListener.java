package com.foodexpress.deliveryservice.messaging;

import com.foodexpress.deliveryservice.config.RabbitMQConfig;
import com.foodexpress.deliveryservice.dto.DeliveryRequest;
import com.foodexpress.deliveryservice.entity.ProcessedEvent;
import com.foodexpress.deliveryservice.exception.ConflictException;
import com.foodexpress.deliveryservice.repository.DeliveryRepository;
import com.foodexpress.deliveryservice.repository.ProcessedEventRepository;
import com.foodexpress.deliveryservice.service.DeliveryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;

/**
 * Consomme OrderPaid / OrderReadyForDelivery pour créer automatiquement la livraison
 * avec contrôle d'idempotence (ProcessedEvent + unicité sur orderId).
 * Volontairement sans @Transactional englobant afin qu'une ConflictException levée par
 * DeliveryService.create() ne marque pas une transaction partagée en rollback-only.
 */
@Component
public class DeliveryEventListener {

    private static final Logger log = LoggerFactory.getLogger(DeliveryEventListener.class);

    private final DeliveryService service;
    private final DeliveryRepository deliveries;
    private final ProcessedEventRepository processedEvents;

    public DeliveryEventListener(DeliveryService service,
                                 DeliveryRepository deliveries,
                                 ProcessedEventRepository processedEvents) {
        this.service = service;
        this.deliveries = deliveries;
        this.processedEvents = processedEvents;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE_ORDER_PAID)
    public void onOrderPaidOrReady(Map<String, Object> event) {
        String eventId = event.get("eventId") != null ? String.valueOf(event.get("eventId")) : null;
        if (eventId != null && processedEvents.existsById(eventId)) {
            log.info("Événement déjà traité (idempotence) : {}", eventId);
            return;
        }

        Object payloadObj = event.get("payload");
        if (!(payloadObj instanceof Map<?, ?> payload)) {
            markProcessed(eventId);
            return;
        }
        Long orderId = toLong(payload.get("orderId"));
        Long userId = toLong(payload.get("userId"));
        Long restaurantId = toLong(payload.get("restaurantId"));
        if (orderId == null) {
            log.warn("Événement ignoré (orderId manquant) : {}", payload);
            markProcessed(eventId);
            return;
        }
        if (deliveries.existsByOrderId(orderId)) {
            log.info("Livraison déjà existante pour orderId={} (idempotence)", orderId);
            markProcessed(eventId);
            return;
        }
        if (userId == null || userId <= 0 || restaurantId == null || restaurantId <= 0) {
            log.warn("Événement ignoré (userId/restaurantId manquant ou invalide) pour orderId={} : {}", orderId, payload);
            markProcessed(eventId);
            return;
        }
        try {
            service.create(new DeliveryRequest(orderId, userId, restaurantId, 30));
            log.info("Livraison créée automatiquement via RabbitMQ pour orderId={}", orderId);
        } catch (ConflictException alreadyExists) {
            log.info("Livraison déjà existante pour orderId={} (idempotence concurrente)", orderId);
        }
        markProcessed(eventId);
    }

    private void markProcessed(String eventId) {
        if (eventId != null && !processedEvents.existsById(eventId)) {
            processedEvents.save(new ProcessedEvent(eventId, Instant.now()));
        }
    }

    private Long toLong(Object value) {
        if (value instanceof Number n) {
            return n.longValue();
        }
        if (value != null) {
            try {
                return Long.parseLong(value.toString());
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }
}
