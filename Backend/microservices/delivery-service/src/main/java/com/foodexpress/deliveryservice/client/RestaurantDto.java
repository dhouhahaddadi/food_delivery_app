package com.foodexpress.deliveryservice.client;

/** Champs utiles de la réponse GET /api/restaurants/{id}. */
public record RestaurantDto(Long id, String name, String address, String city) {
}
