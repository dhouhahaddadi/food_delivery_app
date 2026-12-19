package tn.esprit.orderpayment.dto;

import tn.esprit.orderpayment.client.dto.RestaurantDto;
import tn.esprit.orderpayment.client.dto.UserDto;

/** Commande enrichie avec le client (user-service) et le restaurant (restaurant-service). */
public record OrderDetailsResponse(OrderResponse order, UserDto user, RestaurantDto restaurant) {
}
