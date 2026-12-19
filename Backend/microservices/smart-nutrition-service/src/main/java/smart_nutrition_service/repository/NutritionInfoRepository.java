package smart_nutrition_service.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import smart_nutrition_service.entity.NutritionInfo;

import java.util.List;
import java.util.Optional;

public interface NutritionInfoRepository extends JpaRepository<NutritionInfo, Long> {

    Optional<NutritionInfo> findByDishId(Long dishId);

    List<NutritionInfo> findByCaloriesKcalLessThanEqualOrderByCaloriesKcal(Integer maxCalories);
}
