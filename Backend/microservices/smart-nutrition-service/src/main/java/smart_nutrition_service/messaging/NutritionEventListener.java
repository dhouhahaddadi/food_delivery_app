package smart_nutrition_service.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import smart_nutrition_service.config.RabbitMQConfig;
import smart_nutrition_service.entity.ProcessedEvent;
import smart_nutrition_service.repository.ProcessedEventRepository;
import smart_nutrition_service.service.NutritionService;

import java.time.Instant;
import java.util.Map;

/**
 * Consomme l'événement DishDeleted émis par restaurant-service pour nettoyer les fiches orphelines
 * avec contrôle d'idempotence (ProcessedEvent).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class NutritionEventListener {

    private final NutritionService service;
    private final ProcessedEventRepository processedEvents;

    @RabbitListener(queues = RabbitMQConfig.QUEUE_DISH_DELETED)
    @Transactional
    public void onDishDeleted(Map<String, Object> event) {
        Object rawId = event.get("eventId");
        if (rawId != null) {
            String eventId = String.valueOf(rawId);
            if (processedEvents.existsById(eventId)) {
                log.debug("Événement DishDeleted déjà traité : {}", eventId);
                return;
            }
            processedEvents.save(new ProcessedEvent(eventId, Instant.now()));
        }

        Long dishId = extractDishId(event);
        if (dishId != null) {
            service.deleteIfPresent(dishId);
            log.info("Fiche nutritionnelle supprimée suite à DishDeleted pour dishId={}", dishId);
        }
    }

    private Long extractDishId(Map<String, Object> event) {
        Object payloadObj = event.get("payload");
        if (payloadObj instanceof Map<?, ?> payload) {
            Object did = payload.get("dishId");
            if (did instanceof Number n) {
                return n.longValue();
            }
            if (did != null) {
                return Long.parseLong(did.toString());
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
