package food_waste_service.repository;

import food_waste_service.entity.WasteMetrics;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface WasteMetricsRepository extends JpaRepository<WasteMetrics, Long> {

    Optional<WasteMetrics> findByRestaurantIdAndPeriod(Long restaurantId, LocalDate period);

    List<WasteMetrics> findByRestaurantIdOrderByPeriodDesc(Long restaurantId);
}
