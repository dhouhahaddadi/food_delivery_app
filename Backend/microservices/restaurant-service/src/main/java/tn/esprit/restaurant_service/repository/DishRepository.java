package tn.esprit.restaurant_service.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.restaurant_service.entity.Dish;

import java.util.Collection;
import java.util.List;

public interface DishRepository extends JpaRepository<Dish, Long> {

	// Charge les plats avec toute leur hiérarchie en une requête (utilisé par check-availability)
	@Query("""
			select d from Dish d
			join fetch d.category c
			join fetch c.menu m
			join fetch m.restaurant r
			where d.id in :ids
			""")
	List<Dish> findAllWithHierarchyByIdIn(@Param("ids") Collection<Long> ids);
}
