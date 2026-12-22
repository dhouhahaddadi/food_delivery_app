package smart_nutrition_service.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import smart_nutrition_service.entity.ProcessedEvent;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, String> {
}
