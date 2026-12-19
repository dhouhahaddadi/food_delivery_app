package food_waste_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableFeignClients
@EnableScheduling
public class FoodWasteServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(FoodWasteServiceApplication.class, args);
    }
}
