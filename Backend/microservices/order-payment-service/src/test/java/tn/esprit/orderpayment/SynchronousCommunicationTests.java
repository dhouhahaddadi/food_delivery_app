package tn.esprit.orderpayment;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JCircuitBreakerFactory;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Les trois services distants sont simulés en HTTP : les clients Feign sont les vrais. */
@SpringBootTest
@AutoConfigureMockMvc
class SynchronousCommunicationTests {

    static final RemoteStub RESTAURANT = new RemoteStub();
    static final RemoteStub USER = new RemoteStub();
    static final RemoteStub FOOD_WASTE = new RemoteStub();

    static final String CHECK = "POST /api/dishes/check-availability";

    @DynamicPropertySource
    static void services(DynamicPropertyRegistry registry) {
        String prefix = "spring.cloud.discovery.client.simple.instances.";
        registry.add(prefix + "restaurant-service[0].uri", RESTAURANT::url);
        registry.add(prefix + "user-service[0].uri", USER::url);
        registry.add(prefix + "food-waste-service[0].uri", FOOD_WASTE::url);
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    Resilience4JCircuitBreakerFactory circuitBreakers;

    @BeforeEach
    void everythingWorks() {
        RESTAURANT.reset();
        USER.reset();
        FOOD_WASTE.reset();
        circuitBreakers.getCircuitBreakerRegistry().getAllCircuitBreakers().forEach(c -> c.reset());
        RESTAURANT.on(CHECK, 200, dish(3, "18.50", true, "OK"));
        RESTAURANT.on("GET /api/restaurants/1", 200, "{\"id\":1,\"name\":\"Chez Ali\",\"city\":\"Tunis\",\"status\":\"ACTIVE\"}");
        USER.on("GET /users/1", 200, user("ACTIVE"));
        offer(10, 5);
        offer(11, 5);
    }

    // ---- ajout d'un plat : restaurant-service ----

    @Test
    void lePrixVientDuRestaurant() throws Exception {
        long order = createOrder();
        addItem(order, 3, 2, null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.items[0].unitPrice").value(18.5))
                .andExpect(jsonPath("$.totalAmount").value(37.0));
        assertThat(RESTAURANT.calls()).containsExactly(CHECK);
    }

    @Test
    void platIndisponible409PlatInconnu404() throws Exception {
        long order = createOrder();
        RESTAURANT.on(CHECK, 409, dish(3, "18.50", false, "UNAVAILABLE"));
        addItem(order, 3, 1, null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Dish 3 cannot be ordered: UNAVAILABLE"));
        RESTAURANT.on(CHECK, 409, "{\"allAvailable\":false,\"dishes\":[{\"dishId\":3,\"available\":false,\"reason\":\"NOT_FOUND\"}]}");
        addItem(order, 3, 1, null).andExpect(status().isNotFound());
    }

    @Test
    void restaurantEnPanne503EtPanierInchange() throws Exception {
        long order = createOrder();
        RESTAURANT.on(CHECK, 500, "{}");
        addItem(order, 3, 1, null).andExpect(status().isServiceUnavailable());
        mvc.perform(get("/orders/" + order)).andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void reponseIllisible502() throws Exception {
        long order = createOrder();
        RESTAURANT.on(CHECK, 200, "pas du JSON");
        addItem(order, 3, 1, null).andExpect(status().isBadGateway());
    }

    @Test
    void leCircuitSOuvreApresDesPannesMaisPasApresDes409() throws Exception {
        long order = createOrder();
        RESTAURANT.on(CHECK, 409, dish(3, "18.50", false, "UNAVAILABLE"));
        for (int i = 0; i < 8; i++) {
            addItem(order, 3, 1, null).andExpect(status().isConflict());
        }
        RESTAURANT.on(CHECK, 500, "{}");
        for (int i = 0; i < 8; i++) {
            addItem(order, 3, 1, null).andExpect(status().isServiceUnavailable());
        }
        // 8 refus métier + 5 pannes, puis circuit ouvert : les 3 derniers appels ne partent plus
        assertThat(RESTAURANT.calls()).hasSize(13);
    }

    // ---- confirmation : user-service ----

    @Test
    void confirmationVerifieLUtilisateur() throws Exception {
        long order = orderWithItem(null);
        confirm(order).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMED"));
        assertThat(USER.calls()).containsExactly("GET /users/1");
        assertThat(FOOD_WASTE.calls()).isEmpty();
    }

    @Test
    void confirmationRefuseeSelonLUtilisateur() throws Exception {
        long order = orderWithItem(null);
        USER.on("GET /users/1", 404, "{}");
        confirm(order).andExpect(status().isNotFound());
        USER.on("GET /users/1", 200, user("DISABLED"));
        confirm(order).andExpect(status().isConflict());
        USER.on("GET /users/1", 503, "{}");
        confirm(order).andExpect(status().isServiceUnavailable());
        mvc.perform(get("/orders/" + order)).andExpect(jsonPath("$.status").value("CART"));
    }

    @Test
    void platDevenuIndisponibleAvantConfirmation() throws Exception {
        long order = orderWithItem(null);
        RESTAURANT.on(CHECK, 409, dish(3, "18.50", false, "RESTAURANT_SUSPENDED"));
        confirm(order).andExpect(status().isConflict());
    }

    // ---- offres : food-waste-service ----

    @Test
    void offreAppliqueeReserveePuisLibereeALAnnulation() throws Exception {
        long order = createOrder();
        addItem(order, 3, 2, 10L).andExpect(status().isCreated())
                .andExpect(jsonPath("$.items[0].unitPrice").value(9.9))
                .andExpect(jsonPath("$.items[0].offerId").value(10));
        FOOD_WASTE.on("POST /food-waste/offers/10/reservations", 201, "{\"reservationId\":1,\"offerId\":10,\"quantity\":2}");
        confirm(order).andExpect(status().isOk());

        // Food Waste en panne : la commande n'est pas annulée à moitié
        FOOD_WASTE.on("DELETE /food-waste/reservations?orderId=" + order, 503, "{}");
        mvc.perform(put("/orders/" + order + "/cancel")).andExpect(status().isServiceUnavailable());
        FOOD_WASTE.on("DELETE /food-waste/reservations?orderId=" + order, 204, "");
        mvc.perform(put("/orders/" + order + "/cancel")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void siUneReservationEchoueLesAutresSontLiberees() throws Exception {
        long order = createOrder();
        addItem(order, 3, 1, 10L).andExpect(status().isCreated());
        addItem(order, 3, 1, 11L).andExpect(status().isCreated());
        FOOD_WASTE.on("POST /food-waste/offers/10/reservations", 201, "{\"reservationId\":1,\"offerId\":10,\"quantity\":1}");
        FOOD_WASTE.on("POST /food-waste/offers/11/reservations", 409, "{\"detail\":\"offre expiree\"}");
        FOOD_WASTE.on("DELETE /food-waste/reservations?orderId=" + order, 204, "");
        confirm(order).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Offer 11 cannot be reserved: offre expiree"));
        assertThat(FOOD_WASTE.calls()).endsWith("DELETE /food-waste/reservations?orderId=" + order);
        mvc.perform(get("/orders/" + order)).andExpect(jsonPath("$.status").value("CART"));
    }

    @Test
    void offreInutilisable() throws Exception {
        long order = createOrder();
        addItem(order, 3, 6, 10L).andExpect(status().isConflict());  // 5 portions seulement
        addItem(order, 3, 1, 99L).andExpect(status().isNotFound());
    }

    // ---- autres routes ----

    @Test
    void detailsEnrichisEtRetraitDUnPlat() throws Exception {
        long order = orderWithItem(null);
        String body = mvc.perform(get("/orders/" + order + "/details")).andExpect(status().isOk())
                .andExpect(jsonPath("$.user.firstName").value("Ali"))
                .andExpect(jsonPath("$.restaurant.name").value("Chez Ali"))
                .andReturn().getResponse().getContentAsString();
        String itemId = body.replaceAll(".*\"items\":\\[\\{\"id\":(\\d+).*", "$1");

        mvc.perform(delete("/orders/" + order + "/items/" + itemId)).andExpect(status().isNoContent());
        mvc.perform(get("/orders/" + order)).andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalAmount").value(0.0));
        mvc.perform(delete("/orders/" + order + "/items/" + itemId)).andExpect(status().isNotFound());
    }

    @Test
    void paiementRefusePuisReussi() throws Exception {
        long order = orderWithItem(null);
        pay(order, true).andExpect(status().isConflict()); // pas encore confirmée
        confirm(order).andExpect(status().isOk());
        pay(order, false).andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("FAILED"));
        pay(order, true).andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("SUCCESS"));
        mvc.perform(get("/orders/" + order)).andExpect(jsonPath("$.status").value("PAID"));
        pay(order, true).andExpect(status().isConflict());
    }

    // ---- outils ----

    private ResultActions pay(long order, boolean success) throws Exception {
        return mvc.perform(post("/payments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"orderId\":%d,\"method\":\"CARD\",\"simulateSuccess\":%b}".formatted(order, success)));
    }

    private static String dish(long id, String price, boolean available, String reason) {
        return """
                {"allAvailable":%b,"dishes":[{"dishId":%d,"restaurantId":1,"name":"Couscous","price":%s,"available":%b,"reason":"%s"}]}"""
                .formatted(available, id, price, available, reason);
    }

    private static String user(String status) {
        return "{\"id\":1,\"firstName\":\"Ali\",\"lastName\":\"B\",\"email\":\"a@b.tn\",\"role\":\"CLIENT\",\"status\":\"%s\"}".formatted(status);
    }

    private static void offer(long id, int quantity) {
        FOOD_WASTE.on("GET /food-waste/offers/" + id, 200, """
                {"id":%d,"restaurantId":1,"dishId":3,"discountedPrice":9.90,"quantityAvailable":%d,"startsAt":"%s","expiresAt":"%s","status":"ACTIVE"}"""
                .formatted(id, quantity, Instant.now().minusSeconds(60), Instant.now().plusSeconds(3600)));
    }

    private long createOrder() throws Exception {
        String body = mvc.perform(post("/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":1,\"restaurantId\":1}")).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(body.replaceAll("^\\{\"id\":(\\d+).*", "$1"));
    }

    private long orderWithItem(Long offerId) throws Exception {
        long order = createOrder();
        addItem(order, 3, 1, offerId).andExpect(status().isCreated());
        return order;
    }

    private ResultActions addItem(long order, long dishId, int quantity, Long offerId) throws Exception {
        return mvc.perform(post("/orders/" + order + "/items").contentType(MediaType.APPLICATION_JSON)
                .content("{\"dishId\":%d,\"quantity\":%d,\"offerId\":%s}".formatted(dishId, quantity, offerId)));
    }

    private ResultActions confirm(long order) throws Exception {
        return mvc.perform(put("/orders/" + order + "/confirm"));
    }
}
