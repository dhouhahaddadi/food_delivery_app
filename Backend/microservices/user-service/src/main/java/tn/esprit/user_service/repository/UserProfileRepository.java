package tn.esprit.user_service.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.user_service.entity.Role;
import tn.esprit.user_service.entity.UserProfile;

import java.util.List;
import java.util.UUID;

/** Les adresses et les préférences sont gérées à travers UserProfile (cascade). */
public interface UserProfileRepository extends JpaRepository<UserProfile, Long> {

    boolean existsByEmail(String email);

    boolean existsByAccountId(UUID accountId);

    List<UserProfile> findByRole(Role role);
}
