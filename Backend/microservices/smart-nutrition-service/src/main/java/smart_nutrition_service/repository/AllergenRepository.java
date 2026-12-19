package smart_nutrition_service.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import smart_nutrition_service.entity.Allergen;

import java.util.Optional;

public interface AllergenRepository extends JpaRepository<Allergen, Long> {

    Optional<Allergen> findByCode(String code);
}
