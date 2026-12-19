package tn.esprit.orderpayment.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import tn.esprit.orderpayment.client.dto.OfferDto;
import tn.esprit.orderpayment.client.dto.ReservationDto;
import tn.esprit.orderpayment.client.dto.ReservationRequest;

@FeignClient(name = "food-waste-service")
public interface FoodWasteClient {

    @GetMapping("/food-waste/offers/{id}")
    OfferDto findOffer(@PathVariable("id") Long id);

    @PostMapping("/food-waste/offers/{id}/reservations")
    ReservationDto reserve(@PathVariable("id") Long offerId, @RequestBody ReservationRequest request);

    @DeleteMapping("/food-waste/reservations")
    void release(@RequestParam("orderId") Long orderId);
}
