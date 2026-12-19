package tn.esprit.restaurant_service.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.restaurant_service.entity.Menu;

public interface MenuRepository extends JpaRepository<Menu, Long> {
}
