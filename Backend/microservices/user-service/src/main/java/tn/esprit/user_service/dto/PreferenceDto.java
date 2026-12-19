package tn.esprit.user_service.dto;

import jakarta.validation.constraints.NotNull;
import tn.esprit.user_service.entity.DietType;
import tn.esprit.user_service.entity.Preference;

public record PreferenceDto(
        @NotNull DietType dietType,
        String allergies,
        String favoriteCuisines,
        @NotNull Boolean notificationsEnabled) {

    public static PreferenceDto from(Preference p) {
        return new PreferenceDto(p.getDietType(), p.getAllergies(), p.getFavoriteCuisines(),
                p.isNotificationsEnabled());
    }
}
