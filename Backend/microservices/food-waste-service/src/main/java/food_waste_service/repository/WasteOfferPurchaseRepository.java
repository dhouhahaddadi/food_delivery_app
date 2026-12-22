package food_waste_service.repository;

import food_waste_service.entity.PurchaseStatus;
import food_waste_service.entity.WasteOfferPurchase;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface WasteOfferPurchaseRepository extends JpaRepository<WasteOfferPurchase, Long> {

    List<WasteOfferPurchase> findByOrderIdAndStatus(Long orderId, PurchaseStatus status);

    List<WasteOfferPurchase> findByStatusAndReservedAtBefore(PurchaseStatus status, Instant cutoff);

    Optional<WasteOfferPurchase> findFirstByOfferIdAndOrderIdAndStatus(
            Long offerId, Long orderId, PurchaseStatus status);

    boolean existsByOfferIdAndStatus(Long offerId, PurchaseStatus status);
}
