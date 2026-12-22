package food_waste_service.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/food-waste")
public class FoodWasteController {

    @GetMapping("/ping")
    public String ping() {
        return "YummyGo Food Waste Reduction Service is up and running!";
    }

    @GetMapping
    public String index() {
        return "YummyGo Food Waste Reduction Service is up and running!";
    }
}
