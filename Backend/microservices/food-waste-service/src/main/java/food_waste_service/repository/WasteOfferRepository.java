package food_waste_service.repository;

import food_waste_service.entity.OfferStatus;
import food_waste_service.entity.WasteOffer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface WasteOfferRepository extends JpaRepository<WasteOffer, Long> {

    boolean existsByDishIdAndStatusAndExpiresAtAfter(Long dishId, OfferStatus status, Instant now);

    List<WasteOffer> findByRestaurantIdOrderByExpiresAtDesc(Long restaurantId);

    List<WasteOffer> findByStatusAndStartsAtLessThanEqualAndExpiresAtAfterOrderByExpiresAt(
            OfferStatus status, Instant startedBefore, Instant expiresAfter);

    List<WasteOffer> findByStatusAndExpiresAtLessThanEqual(OfferStatus status, Instant now);
}
