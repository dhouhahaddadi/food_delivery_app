package tn.esprit.user_service.dto;

import tn.esprit.user_service.entity.AccountStatus;
import tn.esprit.user_service.entity.Address;
import tn.esprit.user_service.entity.Role;
import tn.esprit.user_service.entity.UserProfile;

import java.time.LocalDateTime;
import java.util.UUID;

/** defaultAddress est null si l'utilisateur n'a aucune adresse. Delivery la relève à la création d'une livraison. */
public record UserResponse(
        Long id, UUID accountId, String firstName, String lastName, String email,
        String phone, Role role, AccountStatus status, LocalDateTime createdAt,
        AddressResponse defaultAddress) {

    public static UserResponse from(UserProfile u) {
        return new UserResponse(u.getId(), u.getAccountId(), u.getFirstName(), u.getLastName(),
                u.getEmail(), u.getPhone(), u.getRole(), u.getStatus(), u.getCreatedAt(),
                u.getAddresses().stream().filter(Address::isDefault).findFirst()
                        .map(AddressResponse::from).orElse(null));
    }
}
