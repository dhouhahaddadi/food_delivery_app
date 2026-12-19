package tn.esprit.orderpayment.service;

import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tn.esprit.orderpayment.client.FoodWasteClient;
import tn.esprit.orderpayment.client.RemoteCaller;
import tn.esprit.orderpayment.client.RestaurantClient;
import tn.esprit.orderpayment.client.UserClient;
import tn.esprit.orderpayment.client.dto.*;
import tn.esprit.orderpayment.exception.BadGatewayException;
import tn.esprit.orderpayment.exception.ConflictException;
import tn.esprit.orderpayment.exception.ResourceNotFoundException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Tout ce qu'Order & Payment demande en synchrone aux autres services, traduit en règles métier :
 * OrderService ne voit jamais ni Feign ni HTTP.
 */
@Service
public class RemoteCatalog {

    private static final Logger log = LoggerFactory.getLogger(RemoteCatalog.class);

    private static final String RESTAURANT = "restaurant-service";
    private static final String USER = "user-service";
    private static final String FOOD_WASTE = "food-waste-service";

    private final RestaurantClient restaurantClient;
    private final UserClient userClient;
    private final FoodWasteClient foodWasteClient;
    private final RemoteCaller remote;
    private final JsonMapper json;

    public RemoteCatalog(RestaurantClient restaurantClient, UserClient userClient,
                         FoodWasteClient foodWasteClient, RemoteCaller remote, JsonMapper json) {
        this.restaurantClient = restaurantClient;
        this.userClient = userClient;
        this.foodWasteClient = foodWasteClient;
        this.remote = remote;
        this.json = json;
    }

    // ---- restaurant-service ----

    /** Vérifie que les plats sont commandables dans ce restaurant et renvoie leur nom et leur prix. */
    public Map<Long, AvailabilityDto.Dish> checkDishes(Long restaurantId, List<Long> dishIds) {
        AvailabilityDto result;
        try {
            result = remote.call(RESTAURANT, () -> restaurantClient.checkAvailability(
                    new CheckAvailabilityRequest(restaurantId, dishIds)));
        } catch (FeignException.Conflict e) {
            result = read(e, AvailabilityDto.class); // 409 : le corps dit quels plats posent problème
        }
        for (AvailabilityDto.Dish dish : result.dishes()) {
            if ("NOT_FOUND".equals(dish.reason())) {
                throw new ResourceNotFoundException("Dish", dish.dishId());
            }
            if (!dish.available()) {
                throw new ConflictException("Dish " + dish.dishId() + " cannot be ordered: " + dish.reason());
            }
        }
        return result.dishes().stream().collect(Collectors.toMap(AvailabilityDto.Dish::dishId, Function.identity()));
    }

    public RestaurantDto getRestaurant(Long id) {
        try {
            return remote.call(RESTAURANT, () -> restaurantClient.findById(id));
        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException("Restaurant", id);
        }
    }

    // ---- user-service ----

    public UserDto getUser(Long id) {
        try {
            return remote.call(USER, () -> userClient.findById(id));
        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException("User", id);
        }
    }

    // ---- food-waste-service ----

    /** Offre utilisable pour ce plat, maintenant et dans cette quantité. Rien n'est encore réservé. */
    public OfferDto getUsableOffer(Long offerId, Long restaurantId, Long dishId, int quantity) {
        OfferDto offer;
        try {
            offer = remote.call(FOOD_WASTE, () -> foodWasteClient.findOffer(offerId));
        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException("Offer", offerId);
        }
        if (!dishId.equals(offer.dishId()) || !restaurantId.equals(offer.restaurantId())) {
            throw new ConflictException("Offer " + offerId + " does not apply to dish " + dishId);
        }
        Instant now = Instant.now();
        if (!"ACTIVE".equals(offer.status()) || now.isBefore(offer.startsAt()) || !now.isBefore(offer.expiresAt())) {
            throw new ConflictException("Offer " + offerId + " is not active");
        }
        if (quantity > offer.quantityAvailable()) {
            throw new ConflictException("Only " + offer.quantityAvailable() + " left for offer " + offerId);
        }
        return offer;
    }

    /** Réserve toutes les offres d'une commande, ou aucune. */
    public void reserveOffers(Long orderId, Map<Long, Integer> quantityByOffer) {
        try {
            quantityByOffer.forEach((offerId, quantity) -> reserve(orderId, offerId, quantity));
        } catch (RuntimeException e) {
            compensate(orderId);
            throw e;
        }
    }

    public void releaseOffers(Long orderId) {
        try {
            remote.call(FOOD_WASTE, () -> {
                foodWasteClient.release(orderId);
                return null;
            });
        } catch (FeignException.Conflict e) { // offre modifiée au même moment
            throw new ConflictException("Offers of order " + orderId + " are being updated, try again");
        }
    }

    private void reserve(Long orderId, Long offerId, int quantity) {
        try {
            remote.call(FOOD_WASTE, () -> foodWasteClient.reserve(offerId, new ReservationRequest(orderId, quantity)));
        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException("Offer", offerId);
        } catch (FeignException.Conflict e) {
            Object detail = read(e, Map.class).get("detail");
            throw new ConflictException("Offer " + offerId + " cannot be reserved: " + detail);
        }
    }

    /** Annule les réservations déjà faites, sans masquer l'erreur d'origine si cela échoue aussi. */
    private void compensate(Long orderId) {
        try {
            releaseOffers(orderId);
        } catch (RuntimeException e) {
            log.warn("Réservations de la commande {} non libérées : {}", orderId, e.getMessage());
        }
    }

    private <T> T read(FeignException e, Class<T> type) {
        try {
            return json.readValue(e.contentUTF8(), type);
        } catch (JacksonException invalid) {
            throw new BadGatewayException("Réponse 409 illisible : " + invalid.getOriginalMessage());
        }
    }
}
