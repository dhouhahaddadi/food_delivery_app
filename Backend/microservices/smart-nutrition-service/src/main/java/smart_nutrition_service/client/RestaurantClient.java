package smart_nutrition_service.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

// name = nom du service dans Eureka : aucune URL ni port en dur
@FeignClient(name = "restaurant-service")
public interface RestaurantClient {

    @GetMapping("/api/dishes/{id}")
    DishDto getDish(@PathVariable("id") Long id);
}
