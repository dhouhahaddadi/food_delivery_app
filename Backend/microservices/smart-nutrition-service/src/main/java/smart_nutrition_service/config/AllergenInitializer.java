package smart_nutrition_service.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import smart_nutrition_service.entity.Allergen;
import smart_nutrition_service.repository.AllergenRepository;

import java.util.LinkedHashMap;
import java.util.Map;

/** Remplit au démarrage le référentiel des 14 allergènes à déclaration obligatoire. */
@Component
@RequiredArgsConstructor
public class AllergenInitializer implements ApplicationRunner {

    private final AllergenRepository allergens;

    @Override
    public void run(ApplicationArguments args) {
        Map<String, String> reference = new LinkedHashMap<>();
        reference.put("GLUTEN", "Céréales contenant du gluten");
        reference.put("CRUSTACEANS", "Crustacés");
        reference.put("EGGS", "Œufs");
        reference.put("FISH", "Poissons");
        reference.put("PEANUTS", "Arachides");
        reference.put("SOYBEANS", "Soja");
        reference.put("MILK", "Lait");
        reference.put("NUTS", "Fruits à coque");
        reference.put("CELERY", "Céleri");
        reference.put("MUSTARD", "Moutarde");
        reference.put("SESAME", "Graines de sésame");
        reference.put("SULPHITES", "Anhydride sulfureux et sulfites");
        reference.put("LUPIN", "Lupin");
        reference.put("MOLLUSCS", "Mollusques");
        reference.forEach((code, label) -> {
            if (allergens.findByCode(code).isEmpty()) {
                allergens.save(new Allergen(code, label));
            }
        });
    }
}
