package com.foodexpress.deliveryservice.messaging;

import com.foodexpress.deliveryservice.config.RabbitMQConfig;
import com.foodexpress.deliveryservice.dto.DeliveryRequest;
import com.foodexpress.deliveryservice.entity.ProcessedEvent;
import com.foodexpress.deliveryservice.exception.ConflictException;
import com.foodexpress.deliveryservice.repository.ProcessedEventRepository;
import com.foodexpress.deliveryservice.service.DeliveryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;

/**
 * Consomme OrderPaid / OrderReadyForDelivery pour créer automatiquement la livraison
 * avec contrôle d'idempotence (ProcessedEvent + unicité sur orderId).
 */
@Component
public class DeliveryEventListener {

    private static final Logger log = LoggerFactory.getLogger(DeliveryEventListener.class);

    private final DeliveryService service;
    private final ProcessedEventRepository processedEvents;

    public DeliveryEventListener(DeliveryService service, ProcessedEventRepository processedEvents) {
        this.service = service;
        this.processedEvents = processedEvents;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE_ORDER_PAID)
    @Transactional
    public void onOrderPaidOrReady(Map<String, Object> event) {
        Object rawId = event.get("eventId");
        if (rawId != null) {
            String eventId = String.valueOf(rawId);
            if (processedEvents.existsById(eventId)) {
                log.debug("Événement déjà traité (idempotence) : {}", eventId);
                return;
            }
            processedEvents.save(new ProcessedEvent(eventId, Instant.now()));
        }

        Object payloadObj = event.get("payload");
        if (!(payloadObj instanceof Map<?, ?> payload)) {
            return;
        }
        Long orderId = toLong(payload.get("orderId"));
        Long userId = toLong(payload.get("userId"));
        Long restaurantId = toLong(payload.get("restaurantId"));
        if (orderId == null || userId == null || restaurantId == null) {
            log.warn("Événement ignoré (champs manquants) : {}", payload);
            return;
        }
        try {
            service.create(new DeliveryRequest(orderId, userId, restaurantId, 30));
            log.info("Livraison créée automatiquement via RabbitMQ pour orderId={}", orderId);
        } catch (ConflictException alreadyExists) {
            log.debug("Livraison déjà existante pour orderId={} (idempotence)", orderId);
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
