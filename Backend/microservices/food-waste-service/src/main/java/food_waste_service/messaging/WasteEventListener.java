package food_waste_service.messaging;

import food_waste_service.config.RabbitMQConfig;
import food_waste_service.entity.ProcessedEvent;
import food_waste_service.repository.ProcessedEventRepository;
import food_waste_service.service.WasteOfferService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;

/**
 * Consomme les événements RabbitMQ OrderPaid / OrderItemPurchased et PaymentFailed
 * avec contrôle d'idempotence via ProcessedEvent.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class WasteEventListener {

    private final WasteOfferService service;
    private final ProcessedEventRepository processedEvents;

    @RabbitListener(queues = RabbitMQConfig.QUEUE_ORDER_PAID)
    @Transactional
    public void onOrderPaid(Map<String, Object> event) {
        if (!markIfNew(event)) {
            return;
        }
        Long orderId = extractOrderId(event);
        if (orderId != null) {
            service.confirmOrder(orderId);
            log.info("Réservations confirmées pour la commande {}", orderId);
        }
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE_PAYMENT_FAILED)
    @Transactional
    public void onPaymentFailed(Map<String, Object> event) {
        if (!markIfNew(event)) {
            return;
        }
        Long orderId = extractOrderId(event);
        if (orderId != null) {
            service.releaseOrder(orderId);
            log.info("Réservations libérées suite à l'échec de paiement de la commande {}", orderId);
        }
    }

    private boolean markIfNew(Map<String, Object> event) {
        Object rawId = event.get("eventId");
        if (rawId == null) {
            return true;
        }
        String eventId = String.valueOf(rawId);
        if (processedEvents.existsById(eventId)) {
            log.debug("Événement déjà traité (idempotence) : {}", eventId);
            return false;
        }
        processedEvents.save(new ProcessedEvent(eventId, Instant.now()));
        return true;
    }

    @SuppressWarnings("unchecked")
    private Long extractOrderId(Map<String, Object> event) {
        Object payloadObj = event.get("payload");
        if (payloadObj instanceof Map<?, ?> payload) {
            Object oid = payload.get("orderId");
            if (oid instanceof Number n) {
                return n.longValue();
            }
            if (oid != null) {
                return Long.parseLong(oid.toString());
            }
        }
        Object aggId = event.get("aggregateId");
        if (aggId != null) {
            try {
                return Long.parseLong(aggId.toString());
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }
}
