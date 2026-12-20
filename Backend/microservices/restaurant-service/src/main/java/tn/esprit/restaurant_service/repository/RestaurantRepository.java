package tn.esprit.restaurant_service.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.restaurant_service.entity.Restaurant;
import tn.esprit.restaurant_service.entity.RestaurantStatus;

import java.util.List;

public interface RestaurantRepository extends JpaRepository<Restaurant, Long> {

	// Filtres optionnels : null = pas de filtre (le cast donne à PostgreSQL le type du paramètre quand il est null)
	@Query("""
			select r from Restaurant r
			where (:city is null or lower(r.city) = lower(cast(:city as string)))
			  and (:status is null or r.status = :status)
			order by r.name
			""")
	List<Restaurant> search(@Param("city") String city, @Param("status") RestaurantStatus status);
}
