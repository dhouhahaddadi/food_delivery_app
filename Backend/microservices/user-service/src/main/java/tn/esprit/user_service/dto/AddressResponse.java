package tn.esprit.user_service.dto;

import tn.esprit.user_service.entity.Address;

public record AddressResponse(
        Long id, String label, String street, String city, String postalCode,
        Double latitude, Double longitude, Boolean isDefault) {

    public static AddressResponse from(Address a) {
        return new AddressResponse(a.getId(), a.getLabel(), a.getStreet(), a.getCity(), a.getPostalCode(),
                a.getLatitude(), a.getLongitude(), a.isDefault());
    }
}
