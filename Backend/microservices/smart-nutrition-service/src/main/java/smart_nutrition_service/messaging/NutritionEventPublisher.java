package smart_nutrition_service.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import smart_nutrition_service.config.RabbitMQConfig;
import smart_nutrition_service.dto.DishAllergenDto;
import smart_nutrition_service.dto.NutritionResponse;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Publie l'événement NutritionInfoUpdated vers RabbitMQ (destiné à recommendation-service).
 * Non bloquant : si RabbitMQ est indisponible, l'écriture HTTP reste valide.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class NutritionEventPublisher {

    private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;

    @Value("${smart-nutrition.rabbitmq.enabled:false}")
    private boolean rabbitmqEnabled;

    @Value("${smart-nutrition.rabbitmq.exchange:yummygo.events}")
    private String exchange;

    public void publishUpdated(NutritionResponse response) {
        RabbitTemplate rabbitTemplate = rabbitTemplateProvider.getIfAvailable();
        if (!rabbitmqEnabled || rabbitTemplate == null) {
            return;
        }
        List<String> allergenCodes = response.allergens().stream()
                .map(DishAllergenDto::code)
                .toList();
        Map<String, Object> payload = Map.of(
                "dishId", response.dishId(),
                "restaurantId", response.restaurantId(),
                "caloriesKcal", response.caloriesKcal(),
                "allergens", allergenCodes,
                "verificationStatus", response.verificationStatus().name()
        );
        Map<String, Object> envelope = Map.of(
                "eventId", UUID.randomUUID().toString(),
                "eventType", "NutritionInfoUpdated",
                "occurredAt", Instant.now().toString(),
                "aggregateId", String.valueOf(response.dishId()),
                "payload", payload
        );
        try {
            rabbitTemplate.convertAndSend(exchange, RabbitMQConfig.ROUTING_KEY_NUTRITION_UPDATED, envelope);
            log.info("Notification envoyée à RabbitMQ — NutritionInfoUpdated pour dishId={}", response.dishId());
        } catch (Exception exc) {
            log.warn("Impossible de publier NutritionInfoUpdated pour dishId={} : {}", response.dishId(), exc.getMessage());
        }
    }
}
