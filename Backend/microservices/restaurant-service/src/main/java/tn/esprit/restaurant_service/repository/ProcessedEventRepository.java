package tn.esprit.restaurant_service.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.restaurant_service.entity.ProcessedEvent;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, String> {
}
