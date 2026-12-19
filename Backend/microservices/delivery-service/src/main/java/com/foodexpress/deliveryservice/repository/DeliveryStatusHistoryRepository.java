package com.foodexpress.deliveryservice.repository;

import com.foodexpress.deliveryservice.entity.DeliveryStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DeliveryStatusHistoryRepository extends JpaRepository<DeliveryStatusHistory, Long> {

    List<DeliveryStatusHistory> findByDeliveryIdOrderById(Long deliveryId);
}
