package tn.esprit.user_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** isDefault absent = adresse secondaire, sauf pour la toute première adresse. */
public record AddressRequest(
        @Size(max = 50) String label,
        @NotBlank @Size(max = 255) String street,
        @NotBlank @Size(max = 100) String city,
        @Size(max = 10) String postalCode,
        Double latitude,
        Double longitude,
        Boolean isDefault) {
}
