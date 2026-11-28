package tn.esprit.orderpayment.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import tn.esprit.orderpayment.entity.Order;

import java.util.List;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {

	// GET /orders?userId={id}
	List<Order> findByUserId(Long userId);
}
