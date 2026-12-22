package food_waste_service.service;

import feign.FeignException;
import food_waste_service.client.DishDto;
import food_waste_service.client.RemoteCaller;
import food_waste_service.client.RestaurantClient;
import food_waste_service.dto.*;
import food_waste_service.entity.*;
import food_waste_service.exception.ApiException;
import food_waste_service.repository.WasteMetricsRepository;
import food_waste_service.repository.WasteOfferPurchaseRepository;
import food_waste_service.repository.WasteOfferRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Service
@Transactional
@RequiredArgsConstructor
public class WasteOfferService {

    private final WasteOfferRepository offers;
    private final WasteOfferPurchaseRepository purchases;
    private final WasteMetricsRepository metrics;
    private final RestaurantClient restaurantClient;
    private final RemoteCaller remote;

    // ---- offres ----

    public OfferResponse create(OfferRequest r) {
        Instant now = Instant.now();
        Instant startsAt = r.startsAt() == null ? now : r.startsAt();
        if (!r.expiresAt().isAfter(startsAt)) {
            throw invalid("expiresAt doit être postérieure à startsAt");
        }

        DishDto dish = fetchDish(r.dishId());
        if (!r.restaurantId().equals(dish.restaurantId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN_NOT_OWNER",
                    "Le plat " + r.dishId() + " n'appartient pas au restaurant " + r.restaurantId());
        }
        if (!dish.available()) {
            throw conflict("DISH_UNAVAILABLE", "Le plat " + r.dishId() + " n'est pas disponible");
        }
        checkDiscount(r.discountedPrice(), dish.price());
        if (offers.existsByDishIdAndStatusAndExpiresAtAfter(r.dishId(), OfferStatus.ACTIVE, now)) {
            throw conflict("OFFER_ALREADY_ACTIVE", "Une offre est déjà active pour le plat " + r.dishId());
        }

        WasteOffer o = new WasteOffer();
        o.setRestaurantId(dish.restaurantId());
        o.setDishId(dish.id());
        o.setOriginalPrice(dish.price());
        o.setDiscountedPrice(r.discountedPrice());
        o.setQuantityAvailable(r.quantityAvailable());
        o.setStartsAt(startsAt);
        o.setExpiresAt(r.expiresAt());
        WasteMetrics m = today(o);
        m.setOfferedQuantity(m.getOfferedQuantity() + r.quantityAvailable());
        return OfferResponse.from(offers.save(o));
    }

    @Transactional(readOnly = true)
    public OfferResponse get(Long id) {
        return OfferResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public List<OfferResponse> active() {
        Instant now = Instant.now();
        return offers.findByStatusAndStartsAtLessThanEqualAndExpiresAtAfterOrderByExpiresAt(
                OfferStatus.ACTIVE, now, now).stream().map(OfferResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<OfferResponse> byRestaurant(Long restaurantId) {
        return offers.findByRestaurantIdOrderByExpiresAtDesc(restaurantId).stream()
                .map(OfferResponse::from).toList();
    }

    public OfferResponse update(Long id, OfferUpdateRequest r) {
        WasteOffer o = find(id);
        if (o.getStatus() != OfferStatus.ACTIVE) {
            throw conflict("OFFER_NOT_ACTIVE", "Seule une offre active peut être modifiée : " + o.getStatus());
        }
        if (r.status() != null && r.status() != OfferStatus.DISABLED) {
            throw invalid("Seul le statut DISABLED peut être demandé");
        }
        if (r.discountedPrice() != null) {
            checkDiscount(r.discountedPrice(), o.getOriginalPrice());
            o.setDiscountedPrice(r.discountedPrice());
        }
        if (r.expiresAt() != null) {
            if (!r.expiresAt().isAfter(o.getStartsAt())) {
                throw invalid("expiresAt doit être postérieure à startsAt");
            }
            o.setExpiresAt(r.expiresAt());
        }
        if (r.quantityAvailable() != null) {
            WasteMetrics m = today(o);
            m.setOfferedQuantity(m.getOfferedQuantity() + r.quantityAvailable() - o.getQuantityAvailable());
            o.setQuantityAvailable(r.quantityAvailable());
        }
        if (r.status() != null) {
            o.setStatus(OfferStatus.DISABLED);
        }
        return OfferResponse.from(o);
    }

    @Transactional(readOnly = true)
    public List<MetricsResponse> metrics(Long restaurantId) {
        return metrics.findByRestaurantIdOrderByPeriodDesc(restaurantId).stream()
                .map(MetricsResponse::from).toList();
    }

    // ---- réservations (anti-survente) ----

    /**
     * Réserve une quantité pour une commande. Idempotent : si order-payment-service renvoie la même
     * demande (après un timeout par exemple), la réservation existante est rendue telle quelle.
     */
    public ReservationResponse reserve(Long offerId, ReservationRequest r) {
        WasteOffer o = find(offerId);
        WasteOfferPurchase existing = purchases
                .findFirstByOfferIdAndOrderIdAndStatus(offerId, r.orderId(), PurchaseStatus.RESERVED).orElse(null);
        if (existing != null) {
            if (existing.getQuantity() == r.quantity()) {
                return toResponse(existing);
            }
            release(existing);
        }

        Instant now = Instant.now();
        if (o.getStatus() != OfferStatus.ACTIVE || now.isBefore(o.getStartsAt()) || !now.isBefore(o.getExpiresAt())) {
            throw conflict("OFFER_EXPIRED", "L'offre " + offerId + " n'est pas ou plus active");
        }
        if (r.quantity() > o.getQuantityAvailable()) {
            throw conflict("INSUFFICIENT_QUANTITY",
                    "Il ne reste que " + o.getQuantityAvailable() + " portion(s) pour l'offre " + offerId);
        }
        o.setQuantityAvailable(o.getQuantityAvailable() - r.quantity());

        WasteOfferPurchase p = new WasteOfferPurchase();
        p.setOffer(o);
        p.setOrderId(r.orderId());
        p.setQuantity(r.quantity());
        p.setReservedAt(now);
        return toResponse(purchases.save(p));
    }

    /** Appelée en synchrone par order-payment-service (annulation), et plus tard sur l'événement PaymentFailed. */
    public void releaseOrder(Long orderId) {
        purchases.findByOrderIdAndStatus(orderId, PurchaseStatus.RESERVED).forEach(this::release);
    }

    /**
     * Confirme la vente après paiement. À appeler depuis le listener RabbitMQ (OrderPaid / OrderItemPurchased) :
     * cette étape est asynchrone dans l'architecture, aucun endpoint REST ne l'expose.
     */
    public void confirmOrder(Long orderId) {
        for (WasteOfferPurchase p : purchases.findByOrderIdAndStatus(orderId, PurchaseStatus.RESERVED)) {
            p.setStatus(PurchaseStatus.CONFIRMED);
            p.setPurchasedAt(Instant.now());
            WasteOffer o = p.getOffer();
            o.setQuantitySold(o.getQuantitySold() + p.getQuantity());
            WasteMetrics m = today(o);
            m.setSoldQuantity(m.getSoldQuantity() + p.getQuantity());
            if (o.getStatus() == OfferStatus.ACTIVE && o.getQuantityAvailable() == 0
                    && !purchases.existsByOfferIdAndStatus(o.getId(), PurchaseStatus.RESERVED)) {
                o.setStatus(OfferStatus.SOLD_OUT);
            }
        }
    }

    @org.springframework.beans.factory.annotation.Value("${food-waste.reservation-ttl-seconds:900}")
    private long reservationTtlSeconds = 900;

    /** Tâche planifiée : passe les offres échues à EXPIRED et compte leurs invendus. */
    @Scheduled(fixedDelayString = "${food-waste.expiration-check-ms:60000}")
    public void expireOffers() {
        for (WasteOffer o : offers.findByStatusAndExpiresAtLessThanEqual(OfferStatus.ACTIVE, Instant.now())) {
            o.setStatus(OfferStatus.EXPIRED);
            addExpired(o, o.getQuantityAvailable());
        }
    }

    /** Tâche planifiée : libère les réservations non confirmées après expiration du délai (TTL). */
    @Scheduled(fixedDelayString = "${food-waste.expiration-check-ms:60000}")
    public void releaseExpiredReservations() {
        Instant cutoff = Instant.now().minusSeconds(reservationTtlSeconds);
        for (WasteOfferPurchase p : purchases.findByStatusAndReservedAtBefore(PurchaseStatus.RESERVED, cutoff)) {
            release(p);
        }
    }

    // ---- outils ----

    private DishDto fetchDish(Long dishId) {
        try {
            return remote.call("restaurant-service", () -> restaurantClient.getDish(dishId));
        } catch (FeignException.NotFound e) {
            throw new ApiException(HttpStatus.NOT_FOUND, "DISH_NOT_FOUND", "Plat introuvable : " + dishId);
        }
    }

    private void release(WasteOfferPurchase p) {
        p.setStatus(PurchaseStatus.RELEASED);
        WasteOffer o = p.getOffer();
        o.setQuantityAvailable(o.getQuantityAvailable() + p.getQuantity());
        if (o.getStatus() == OfferStatus.EXPIRED) {
            addExpired(o, p.getQuantity());
        }
    }

    private void addExpired(WasteOffer o, int quantity) {
        WasteMetrics m = today(o);
        m.setExpiredQuantity(m.getExpiredQuantity() + quantity);
    }

    private WasteMetrics today(WasteOffer o) {
        LocalDate day = LocalDate.now();
        return metrics.findByRestaurantIdAndPeriod(o.getRestaurantId(), day)
                .orElseGet(() -> metrics.save(new WasteMetrics(o.getRestaurantId(), day)));
    }

    private void checkDiscount(BigDecimal discounted, BigDecimal original) {
        if (discounted.compareTo(original) >= 0) {
            throw invalid("Le prix réduit doit être inférieur au prix normal (" + original + ")");
        }
    }

    private WasteOffer find(Long id) {
        return offers.findById(id).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "OFFER_NOT_FOUND", "Offre introuvable : " + id));
    }

    private ReservationResponse toResponse(WasteOfferPurchase p) {
        return new ReservationResponse(p.getId(), p.getOffer().getId(), p.getOrderId(), p.getQuantity(),
                p.getOffer().getDiscountedPrice(), p.getStatus(), p.getReservedAt());
    }

    private static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }

    private static ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
    }
}
