package com.foodexpress.deliveryservice.repository;

import com.foodexpress.deliveryservice.entity.Driver;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DriverRepository extends JpaRepository<Driver, Long> {
    boolean existsByUserId(Long userId);

    List<Driver> findByAvailable(boolean available);
}
