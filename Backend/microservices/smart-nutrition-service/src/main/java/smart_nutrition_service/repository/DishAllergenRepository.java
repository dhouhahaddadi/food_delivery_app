package smart_nutrition_service.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import smart_nutrition_service.entity.DishAllergen;

import java.util.Collection;
import java.util.List;

public interface DishAllergenRepository extends JpaRepository<DishAllergen, Long> {

    List<DishAllergen> findByDishId(Long dishId);

    List<DishAllergen> findByDishIdIn(Collection<Long> dishIds);

    /** Suppression immédiate, pour pouvoir réinsérer le même allergène dans la même transaction. */
    @Modifying(flushAutomatically = true)
    @Query("delete from DishAllergen a where a.dishId = :dishId")
    void deleteForDish(Long dishId);
}
