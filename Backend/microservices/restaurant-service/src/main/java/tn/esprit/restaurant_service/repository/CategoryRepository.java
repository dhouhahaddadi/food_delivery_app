package tn.esprit.restaurant_service.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.restaurant_service.entity.Category;

public interface CategoryRepository extends JpaRepository<Category, Long> {
}
