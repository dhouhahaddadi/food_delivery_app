package food_waste_service;

import food_waste_service.messaging.WasteEventListener;
import food_waste_service.repository.WasteOfferPurchaseRepository;
import food_waste_service.repository.WasteOfferRepository;
import food_waste_service.service.WasteOfferService;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class WasteOfferIntegrationTests {

    static final RemoteStub RESTAURANT = new RemoteStub();
    static final AtomicLong DISH_IDS = new AtomicLong(100);

    @DynamicPropertySource
    static void services(DynamicPropertyRegistry registry) {
        registry.add("spring.cloud.discovery.client.simple.instances.restaurant-service[0].uri", RESTAURANT::url);
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    WasteOfferService service;
    @Autowired
    WasteOfferRepository offers;
    @Autowired
    WasteOfferPurchaseRepository purchases;
    @Autowired
    WasteEventListener eventListener;

    long dish;

    @BeforeEach
    void availableDish() {
        RESTAURANT.reset();
        dish = DISH_IDS.incrementAndGet();
        dishReply(200, """
                {"id":%d,"restaurantId":1,"name":"Couscous","price":20.00,"available":true,"champInconnu":1}"""
                .formatted(dish));
    }

    @Test
    void offreCreeeAvecLePrixDuRestaurant() throws Exception {
        create(1, "12.50", 5).andExpect(status().isCreated())
                .andExpect(jsonPath("$.originalPrice").value(20.0))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        assertThat(RESTAURANT.calls()).containsExactly("GET /api/dishes/" + dish);
        mvc.perform(get("/food-waste/offers/active"))
                .andExpect(jsonPath("$[?(@.dishId==" + dish + ")]").isNotEmpty());
        // Une seule offre active par plat
        create(1, "10", 5).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("OFFER_ALREADY_ACTIVE"));
    }

    @Test
    void reglesDeCreation() throws Exception {
        create(1, "20.00", 5).andExpect(status().isBadRequest());
        create(2, "10", 5).andExpect(status().isForbidden());
        create(1, "10", 0).andExpect(status().isBadRequest());
        dishReply(200, "{\"id\":%d,\"restaurantId\":1,\"price\":20,\"available\":false}".formatted(dish));
        create(1, "10", 5).andExpect(status().isConflict());
    }

    @Test
    void erreursDistantesTraduites() throws Exception {
        dishReply(404, "{}");
        create(1, "10", 5).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("DISH_NOT_FOUND"));
        dishReply(500, "{}");
        create(1, "10", 5).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("RESTAURANT_UNAVAILABLE"));
        dishReply(200, "ceci n'est pas du JSON");
        create(1, "10", 5).andExpect(status().isBadGateway());
    }

    @Test
    void reservationIdempotentePuisLiberee() throws Exception {
        long offer = createdOffer(5);
        reserve(offer, 900 + dish, 3).andExpect(status().isCreated())
                .andExpect(jsonPath("$.discountedPrice").value(10.0));
        reserve(offer, 900 + dish, 3).andExpect(status().isCreated());
        quantity(offer, 2);
        reserve(offer, 5000 + dish, 3).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_QUANTITY"));

        mvc.perform(delete("/food-waste/reservations").param("orderId", String.valueOf(900 + dish)))
                .andExpect(status().isNoContent());
        quantity(offer, 5);
    }

    @Test
    void venteConfirmeeEpuiseLOffre() throws Exception {
        long offer = createdOffer(2);
        reserve(offer, 7000 + dish, 2).andExpect(status().isCreated());
        service.confirmOrder(7000 + dish);
        mvc.perform(get("/food-waste/offers/" + offer)).andExpect(jsonPath("$.status").value("SOLD_OUT"))
                .andExpect(jsonPath("$.quantitySold").value(2));
    }

    @Test
    void offreEchueExpireEtNEstPlusReservable() throws Exception {
        long offer = createdOffer(2);
        var entity = offers.findById(offer).orElseThrow();
        entity.setExpiresAt(Instant.now().minusSeconds(1));
        offers.save(entity);
        reserve(offer, 1, 1).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OFFER_EXPIRED"));
        service.expireOffers();
        mvc.perform(get("/food-waste/offers/" + offer)).andExpect(jsonPath("$.status").value("EXPIRED"));
    }

    @Test
    void modificationEtDesactivation() throws Exception {
        long offer = createdOffer(2);
        mvc.perform(json(patch("/food-waste/offers/" + offer), "{\"discountedPrice\":8,\"quantityAvailable\":4}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.quantityAvailable").value(4));
        mvc.perform(json(patch("/food-waste/offers/" + offer), "{\"status\":\"DISABLED\"}"))
                .andExpect(status().isOk());
        mvc.perform(json(patch("/food-waste/offers/" + offer), "{\"quantityAvailable\":4}"))
                .andExpect(status().isConflict());
        mvc.perform(get("/food-waste/restaurants/1/metrics")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].offeredQuantity").isNumber());
    }

    @Test
    void pasDeSurventeEnConcurrence() throws Exception {
        long offer = createdOffer(3);
        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Callable<Integer>> buyers = java.util.stream.LongStream.range(0, 16)
                .<Callable<Integer>>mapToObj(i -> () -> reserve(offer, 100_000 + dish * 100 + i, 1)
                        .andReturn().getResponse().getStatus()).toList();
        long accepted = 0;
        for (var result : pool.invokeAll(buyers)) {
            assertThat(result.get()).isIn(201, 409);
            accepted += result.get() == 201 ? 1 : 0;
        }
        pool.shutdown();
        assertThat(accepted).isBetween(1L, 3L);
        quantity(offer, (int) (3 - accepted));
    }

    @Test
    void evenementsRabbitMqIdempotentsEtTtlReservation() throws Exception {
        long offer = createdOffer(5);
        long order1 = 8000 + dish;
        reserve(offer, order1, 2).andExpect(status().isCreated());

        // OrderPaid reçu deux fois : traité une seule fois (idempotence)
        var paidEvent = java.util.Map.<String, Object>of(
                "eventId", "evt-paid-" + order1,
                "eventType", "OrderPaid",
                "payload", java.util.Map.of("orderId", order1));
        eventListener.onOrderPaid(paidEvent);
        eventListener.onOrderPaid(paidEvent);
        mvc.perform(get("/food-waste/offers/" + offer)).andExpect(jsonPath("$.quantitySold").value(2));

        // Réservation expirée par TTL -> libérée automatiquement
        long order2 = 9000 + dish;
        reserve(offer, order2, 1).andExpect(status().isCreated());
        quantity(offer, 2);
        var purchase = purchases.findByOrderIdAndStatus(order2, food_waste_service.entity.PurchaseStatus.RESERVED).get(0);
        purchase.setReservedAt(Instant.now().minusSeconds(3600));
        purchases.save(purchase);

        service.releaseExpiredReservations();
        quantity(offer, 3);

        // PaymentFailed idempotent
        long order3 = 9500 + dish;
        reserve(offer, order3, 1).andExpect(status().isCreated());
        quantity(offer, 2);
        var failedEvent = java.util.Map.<String, Object>of(
                "eventId", "evt-fail-" + order3,
                "eventType", "PaymentFailed",
                "payload", java.util.Map.of("orderId", order3));
        eventListener.onPaymentFailed(failedEvent);
        eventListener.onPaymentFailed(failedEvent);
        quantity(offer, 3);
    }

    // ---- outils ----

    private void dishReply(int status, String body) {
        RESTAURANT.on("GET /api/dishes/" + dish, status, body);
    }

    private ResultActions create(long restaurantId, String price, int quantity) throws Exception {
        return mvc.perform(json(post("/food-waste/offers"), """
                {"restaurantId":%d,"dishId":%d,"discountedPrice":%s,"quantityAvailable":%d,"expiresAt":"%s"}"""
                .formatted(restaurantId, dish, price, quantity, Instant.now().plusSeconds(3600))));
    }

    private long createdOffer(int quantity) throws Exception {
        String body = create(1, "10", quantity).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(body.replaceAll("^\\{\"id\":(\\d+).*", "$1"));
    }

    private ResultActions reserve(long offer, long order, int quantity) throws Exception {
        return mvc.perform(json(post("/food-waste/offers/" + offer + "/reservations"),
                "{\"orderId\":%d,\"quantity\":%d}".formatted(order, quantity)));
    }

    private void quantity(long offer, int expected) throws Exception {
        mvc.perform(get("/food-waste/offers/" + offer))
                .andExpect(jsonPath("$.quantityAvailable").value(expected));
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
