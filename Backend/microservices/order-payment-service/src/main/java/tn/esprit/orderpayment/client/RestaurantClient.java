package tn.esprit.orderpayment.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import tn.esprit.orderpayment.client.dto.AvailabilityDto;
import tn.esprit.orderpayment.client.dto.CheckAvailabilityRequest;
import tn.esprit.orderpayment.client.dto.RestaurantDto;

// name = nom du service dans Eureka : aucune URL ni port en dur
@FeignClient(name = "restaurant-service")
public interface RestaurantClient {

    /** 200 si tous les plats sont commandables, sinon 409 avec le même corps JSON. */
    @PostMapping("/api/dishes/check-availability")
    AvailabilityDto checkAvailability(@RequestBody CheckAvailabilityRequest request);

    @GetMapping("/api/restaurants/{id}")
    RestaurantDto findById(@PathVariable("id") Long id);
}
