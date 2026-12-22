package tn.esprit.restaurant_service.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.restaurant_service.config.RabbitMQConfig;
import tn.esprit.restaurant_service.entity.ProcessedEvent;
import tn.esprit.restaurant_service.repository.ProcessedEventRepository;

import java.time.Instant;
import java.util.Map;

/**
 * Consomme l'événement OrderCreated émis par order-payment-service avec idempotence (ProcessedEvent).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RestaurantEventListener {

	private final ProcessedEventRepository processedEvents;

	@RabbitListener(queues = RabbitMQConfig.QUEUE_ORDER_CREATED)
	@Transactional
	public void onOrderCreated(Map<String, Object> event) {
		Object rawId = event.get("eventId");
		if (rawId != null) {
			String eventId = String.valueOf(rawId);
			if (processedEvents.existsById(eventId)) {
				log.debug("Événement OrderCreated déjà traité : {}", eventId);
				return;
			}
			processedEvents.save(new ProcessedEvent(eventId, Instant.now()));
		}
		log.info("Nouvelle commande reçue par restaurant-service : {}", event.get("payload"));
	}
}
