package tn.esprit.orderpayment.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.orderpayment.config.RabbitMQConfig;
import tn.esprit.orderpayment.entity.ProcessedEvent;
import tn.esprit.orderpayment.repository.ProcessedEventRepository;

import java.time.Instant;
import java.util.Map;

/**
 * Consomme DeliveryStatusChanged émis par delivery-service avec idempotence (ProcessedEvent).
 */
@Component
public class OrderEventListener {

    private static final Logger log = LoggerFactory.getLogger(OrderEventListener.class);

    private final ProcessedEventRepository processedEvents;

    public OrderEventListener(ProcessedEventRepository processedEvents) {
        this.processedEvents = processedEvents;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE_DELIVERY_STATUS)
    @Transactional
    public void onDeliveryStatusChanged(Map<String, Object> event) {
        Object rawId = event.get("eventId");
        if (rawId != null) {
            String eventId = String.valueOf(rawId);
            if (processedEvents.existsById(eventId)) {
                log.debug("Événement DeliveryStatusChanged déjà traité : {}", eventId);
                return;
            }
            processedEvents.save(new ProcessedEvent(eventId, Instant.now()));
        }
        log.info("Mise à jour livraison reçue par order-payment-service : {}", event.get("payload"));
    }
}
