package com.foodexpress.deliveryservice;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SynchronousCommunicationTests {

    static final RemoteStub USER = new RemoteStub();
    static final RemoteStub RESTAURANT = new RemoteStub();
    static final AtomicLong IDS = new AtomicLong(1000);

    @DynamicPropertySource
    static void services(DynamicPropertyRegistry registry) {
        String prefix = "spring.cloud.discovery.client.simple.instances.";
        registry.add(prefix + "user-service[0].uri", USER::url);
        registry.add(prefix + "restaurant-service[0].uri", RESTAURANT::url);
    }

    @Autowired
    MockMvc mvc;

    @BeforeEach
    void everythingWorks() {
        USER.reset();
        RESTAURANT.reset();
        USER.on("GET /users/1", 200, """
                {"id":1,"firstName":"Ali","lastName":"Ben Salah","phone":"20000000","role":"CLIENT","status":"ACTIVE","defaultAddress":{"street":"1 rue A","postalCode":"1001","city":"Tunis"}}""");
        RESTAURANT.on("GET /api/restaurants/1", 200, """
                {"id":1,"name":"Chez Ali","address":"5 av. Bourguiba","city":"Ariana"}""");
    }

    @Test
    void adressesReleveesALaCreation() throws Exception {
        long order = IDS.incrementAndGet();
        createDelivery(order, 1, 1).andExpect(status().isCreated())
                .andExpect(jsonPath("$.deliveryAddress").value("1 rue A, 1001, Tunis"))
                .andExpect(jsonPath("$.customerName").value("Ali Ben Salah"))
                .andExpect(jsonPath("$.customerPhone").value("20000000"))
                .andExpect(jsonPath("$.pickupAddress").value("Chez Ali, 5 av. Bourguiba, Ariana"));
        assertThat(USER.calls()).containsExactly("GET /users/1");
        assertThat(RESTAURANT.calls()).containsExactly("GET /api/restaurants/1");

        // Une seule livraison par commande, refusée sans rappeler les autres services
        createDelivery(order, 1, 1).andExpect(status().isConflict());
        assertThat(USER.calls()).hasSize(1);
        mvc.perform(get("/deliveries").param("orderId", String.valueOf(order)))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void erreursDistantesALaCreation() throws Exception {
        long order = IDS.incrementAndGet();
        createDelivery(order, 2, 1).andExpect(status().isNotFound());
        createDelivery(order, 1, 2).andExpect(status().isNotFound());
        USER.on("GET /users/1", 200, "{\"id\":1,\"role\":\"CLIENT\",\"status\":\"ACTIVE\",\"defaultAddress\":null}");
        createDelivery(order, 1, 1).andExpect(status().isConflict());
        USER.on("GET /users/1", 500, "{}");
        createDelivery(order, 1, 1).andExpect(status().isServiceUnavailable());
        USER.on("GET /users/1", 200, "<html>");
        createDelivery(order, 1, 1).andExpect(status().isBadGateway());
        mvc.perform(get("/deliveries").param("orderId", String.valueOf(order)))
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void seulUnUtilisateurLivreurPeutDevenirLivreur() throws Exception {
        createDriver(1).andExpect(status().isConflict()); // rôle CLIENT
        createDriver(404).andExpect(status().isNotFound());
        createdDriver();
    }

    @Test
    void cycleCompletAvecHistoriqueEtDisponibilite() throws Exception {
        long delivery = id(createDelivery(IDS.incrementAndGet(), 1, 1));
        long driver = createdDriver();

        mvc.perform(put("/deliveries/" + delivery + "/assign/" + driver)).andExpect(status().isOk());
        mvc.perform(get("/deliveries/drivers/" + driver)).andExpect(jsonPath("$.available").value(false));
        // Pas de changement de disponibilité pendant une livraison active
        availability(driver, true).andExpect(status().isConflict());

        for (String next : new String[]{"PICKED_UP", "ON_THE_WAY", "DELIVERED"}) {
            mvc.perform(put("/deliveries/" + delivery + "/status").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"status\":\"%s\"}".formatted(next))).andExpect(status().isOk());
        }
        mvc.perform(get("/deliveries/" + delivery + "/history")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[0].status").value("PENDING"))
                .andExpect(jsonPath("$[4].status").value("DELIVERED"));

        availability(driver, false).andExpect(status().isOk());
        mvc.perform(get("/deliveries/drivers").param("available", "true"))
                .andExpect(jsonPath("$[?(@.id==" + driver + ")]").isEmpty());
    }

    // ---- outils ----

    private ResultActions createDelivery(long order, long user, long restaurant) throws Exception {
        return mvc.perform(post("/deliveries").contentType(MediaType.APPLICATION_JSON)
                .content("{\"orderId\":%d,\"userId\":%d,\"restaurantId\":%d}".formatted(order, user, restaurant)));
    }

    private ResultActions createDriver(long user) throws Exception {
        return mvc.perform(post("/deliveries/drivers").contentType(MediaType.APPLICATION_JSON)
                .content("{\"userId\":%d,\"vehicleType\":\"SCOOTER\"}".formatted(user)));
    }

    private long createdDriver() throws Exception {
        long user = IDS.incrementAndGet();
        USER.on("GET /users/" + user, 200, "{\"id\":%d,\"role\":\"DRIVER\",\"status\":\"ACTIVE\"}".formatted(user));
        return id(createDriver(user));
    }

    private ResultActions availability(long driver, boolean available) throws Exception {
        return mvc.perform(patch("/deliveries/drivers/" + driver + "/availability")
                .contentType(MediaType.APPLICATION_JSON).content("{\"available\":%b}".formatted(available)));
    }

    private static long id(ResultActions created) throws Exception {
        String body = created.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return Long.parseLong(body.replaceAll("^\\{\"id\":(\\d+).*", "$1"));
    }
}
