package food_waste_service.controller;

import food_waste_service.dto.*;
import food_waste_service.service.WasteOfferService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/food-waste")
@RequiredArgsConstructor
@Tag(name = "Food Waste Reduction", description = "Gestion des offres anti-gaspillage, réservations atomiques et métriques (YummyGo)")
public class WasteOfferController {

    private final WasteOfferService service;

    // ---- offres ----

    /** Vérifie le plat en synchrone auprès de restaurant-service avant de créer l'offre. */
    @PostMapping("/offers")
    @ResponseStatus(HttpStatus.CREATED)
    public OfferResponse create(@Valid @RequestBody OfferRequest request) {
        return service.create(request);
    }

    @GetMapping("/offers/active")
    public List<OfferResponse> active() {
        return service.active();
    }

    @GetMapping("/offers/{id}")
    public OfferResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @GetMapping("/restaurants/{restaurantId}/offers")
    public List<OfferResponse> byRestaurant(@PathVariable Long restaurantId) {
        return service.byRestaurant(restaurantId);
    }

    @PatchMapping("/offers/{id}")
    public OfferResponse update(@PathVariable Long id, @Valid @RequestBody OfferUpdateRequest request) {
        return service.update(id, request);
    }

    @GetMapping("/restaurants/{restaurantId}/metrics")
    public List<MetricsResponse> metrics(@PathVariable Long restaurantId) {
        return service.metrics(restaurantId);
    }

    // ---- réservations : appels internes d'order-payment-service (OpenFeign) ----

    @PostMapping("/offers/{id}/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationResponse reserve(@PathVariable Long id, @Valid @RequestBody ReservationRequest request) {
        return service.reserve(id, request);
    }

    /** Rend les quantités réservées par une commande. Sans effet s'il n'y a rien à libérer. */
    @DeleteMapping("/reservations")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void release(@RequestParam Long orderId) {
        service.releaseOrder(orderId);
    }
}
