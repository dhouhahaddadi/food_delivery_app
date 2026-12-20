package com.foodexpress.deliveryservice.service;

import com.foodexpress.deliveryservice.client.RemoteCaller;
import com.foodexpress.deliveryservice.client.RestaurantClient;
import com.foodexpress.deliveryservice.client.RestaurantDto;
import com.foodexpress.deliveryservice.client.UserClient;
import com.foodexpress.deliveryservice.client.UserDto;
import com.foodexpress.deliveryservice.exception.ConflictException;
import com.foodexpress.deliveryservice.exception.NotFoundException;
import feign.FeignException;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Ce que Delivery demande en synchrone aux autres services : adresses et vérification du livreur. */
@Service
public class RemoteDirectory {

    private final UserClient users;
    private final RestaurantClient restaurants;
    private final RemoteCaller remote;

    public RemoteDirectory(UserClient users, RestaurantClient restaurants, RemoteCaller remote) {
        this.users = users;
        this.restaurants = restaurants;
        this.remote = remote;
    }

    /** Destinataire d'une livraison. phone est null si le client n'en a pas renseigné. */
    public record Customer(String name, String phone, String address) {
    }

    /** Nom, téléphone et adresse par défaut du client, lus en un seul appel à user-service. */
    public Customer customer(Long userId) {
        UserDto user = findUser(userId);
        UserDto.Address address = user.defaultAddress();
        if (address == null) {
            throw new ConflictException("Le client " + userId + " n'a aucune adresse de livraison");
        }
        String name = Stream.of(user.firstName(), user.lastName()).filter(Objects::nonNull)
                .collect(Collectors.joining(" "));
        return new Customer(name, user.phone(), join(address.street(), address.postalCode(), address.city()));
    }

    /** Adresse de retrait : celle du restaurant dans restaurant-service. */
    public String pickupAddress(Long restaurantId) {
        RestaurantDto restaurant;
        try {
            restaurant = remote.call("restaurant-service", () -> restaurants.findById(restaurantId));
        } catch (FeignException.NotFound e) {
            throw new NotFoundException("Restaurant introuvable : " + restaurantId);
        }
        return join(restaurant.name(), restaurant.address(), restaurant.city());
    }

    /** Un livreur doit correspondre à un utilisateur actif qui a le rôle DRIVER. */
    public void requireDriver(Long userId) {
        UserDto user = findUser(userId);
        if (!user.active() || !"DRIVER".equals(user.role())) {
            throw new ConflictException("L'utilisateur " + userId + " n'est pas un livreur actif");
        }
    }

    private UserDto findUser(Long userId) {
        try {
            return remote.call("user-service", () -> users.findById(userId));
        } catch (FeignException.NotFound e) {
            throw new NotFoundException("Utilisateur introuvable : " + userId);
        }
    }

    private static String join(String... parts) {
        return Stream.of(parts).filter(Objects::nonNull).filter(p -> !p.isBlank()).collect(Collectors.joining(", "));
    }
}
