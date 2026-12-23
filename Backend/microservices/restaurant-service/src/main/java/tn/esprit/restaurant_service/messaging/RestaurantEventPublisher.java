package tn.esprit.restaurant_service.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tn.esprit.restaurant_service.config.RabbitMQConfig;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Publie les événements RabbitMQ OrderReadyForDelivery et DishDeleted sur yummygo.events.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RestaurantEventPublisher {

	private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;

	@Value("${restaurant.rabbitmq.enabled:false}")
	private boolean rabbitmqEnabled;

	@Value("${restaurant.rabbitmq.exchange:yummygo.events}")
	private String exchange;

	public void publishOrderReadyForDelivery(Long orderId, Long restaurantId, Long userId) {
		Map<String, Object> payload = userId != null
				? Map.of("orderId", orderId, "restaurantId", restaurantId, "userId", userId)
				: Map.of("orderId", orderId, "restaurantId", restaurantId);
		publish("OrderReadyForDelivery", String.valueOf(orderId), RabbitMQConfig.ROUTING_KEY_ORDER_READY, payload);
	}

	public void publishDishDeleted(Long dishId, Long restaurantId) {
		Map<String, Object> payload = Map.of(
				"dishId", dishId,
				"restaurantId", restaurantId
		);
		publish("DishDeleted", String.valueOf(dishId), RabbitMQConfig.ROUTING_KEY_DISH_DELETED, payload);
	}

	private void publish(String eventType, String aggregateId, String routingKey, Map<String, Object> payload) {
		RabbitTemplate rabbitTemplate = rabbitTemplateProvider.getIfAvailable();
		if (!rabbitmqEnabled || rabbitTemplate == null) {
			return;
		}
		Map<String, Object> envelope = Map.of(
				"eventId", UUID.randomUUID().toString(),
				"eventType", eventType,
				"occurredAt", Instant.now().toString(),
				"aggregateId", aggregateId,
				"payload", payload
		);
		try {
			rabbitTemplate.convertAndSend(exchange, routingKey, envelope);
			log.info("Notification envoyée à RabbitMQ — {} (routingKey={}) pour aggregateId={}", eventType, routingKey, aggregateId);
		} catch (Exception exc) {
			log.warn("Impossible de publier {} ({}) : {}", eventType, aggregateId, exc.getMessage());
		}
	}
}
