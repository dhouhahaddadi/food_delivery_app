package tn.esprit.orderpayment.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.orderpayment.entity.ProcessedEvent;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, String> {
}
