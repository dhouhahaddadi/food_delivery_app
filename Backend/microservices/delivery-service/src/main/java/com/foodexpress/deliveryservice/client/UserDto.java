package com.foodexpress.deliveryservice.client;

/** Champs utiles de la réponse GET /users/{id}. defaultAddress est null si le client n'a pas d'adresse. */
public record UserDto(Long id, String firstName, String lastName, String phone, String role, String status,
                      Address defaultAddress) {

    public record Address(String street, String postalCode, String city) {
    }

    public boolean active() {
        return "ACTIVE".equals(status);
    }
}
