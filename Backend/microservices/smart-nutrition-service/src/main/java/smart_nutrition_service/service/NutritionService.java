package smart_nutrition_service.service;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import smart_nutrition_service.client.DishDto;
import smart_nutrition_service.client.RemoteCaller;
import smart_nutrition_service.client.RestaurantClient;
import smart_nutrition_service.dto.AllergenResponse;
import smart_nutrition_service.dto.DishAllergenDto;
import smart_nutrition_service.dto.NutritionRequest;
import smart_nutrition_service.dto.NutritionResponse;
import smart_nutrition_service.entity.Allergen;
import smart_nutrition_service.entity.DishAllergen;
import smart_nutrition_service.entity.NutritionInfo;
import smart_nutrition_service.entity.VerificationStatus;
import smart_nutrition_service.exception.ApiException;
import smart_nutrition_service.messaging.NutritionEventPublisher;
import smart_nutrition_service.repository.AllergenRepository;
import smart_nutrition_service.repository.DishAllergenRepository;
import smart_nutrition_service.repository.NutritionInfoRepository;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional
@RequiredArgsConstructor
public class NutritionService {

    /** Résultat d'un PUT : created distingue 201 et 200. */
    public record Saved(NutritionResponse info, boolean created) {
    }

    private final NutritionInfoRepository infos;
    private final DishAllergenRepository dishAllergens;
    private final AllergenRepository allergens;
    private final RestaurantClient restaurantClient;
    private final RemoteCaller remote;
    private final NutritionEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public NutritionResponse get(Long dishId) {
        return NutritionResponse.from(find(dishId), dishAllergens.findByDishId(dishId));
    }

    /** Un plat qui contient l'allergène, même à l'état de traces (MAY_CONTAIN), est écarté. */
    @Transactional(readOnly = true)
    public List<NutritionResponse> search(Integer maxCalories, Set<String> excludeAllergens) {
        return search(maxCalories, excludeAllergens, null, null);
    }

    @Transactional(readOnly = true)
    public List<NutritionResponse> search(Integer maxCalories, Set<String> excludeAllergens,
                                          Long restaurantId, Boolean verifiedOnly) {
        Set<String> excluded = excludeAllergens == null ? Set.of()
                : excludeAllergens.stream().map(this::findAllergen).map(Allergen::getCode).collect(Collectors.toSet());
        List<NutritionInfo> found = infos.findByCaloriesKcalLessThanEqualOrderByCaloriesKcal(
                maxCalories == null ? Integer.MAX_VALUE : maxCalories);
        if (restaurantId != null) {
            found = found.stream().filter(n -> restaurantId.equals(n.getRestaurantId())).toList();
        }
        if (Boolean.TRUE.equals(verifiedOnly)) {
            found = found.stream().filter(n -> n.getVerificationStatus() == VerificationStatus.VERIFIED).toList();
        }
        Map<Long, List<DishAllergen>> byDish = dishAllergens
                .findByDishIdIn(found.stream().map(NutritionInfo::getDishId).toList()).stream()
                .collect(Collectors.groupingBy(DishAllergen::getDishId));
        return found.stream()
                .map(n -> NutritionResponse.from(n, byDish.getOrDefault(n.getDishId(), List.of())))
                .filter(n -> n.allergens().stream().map(DishAllergenDto::code).noneMatch(excluded::contains))
                .toList();
    }

    public Saved save(Long dishId, NutritionRequest r) {
        // Allergènes contrôlés d'abord : inutile d'appeler le service distant pour une requête invalide
        List<DishAllergen> declared = new ArrayList<>();
        Set<String> codes = new HashSet<>();
        for (DishAllergenDto a : r.allergens() == null ? List.<DishAllergenDto>of() : r.allergens()) {
            Allergen allergen = findAllergen(a.code());
            if (!codes.add(allergen.getCode())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "Allergène déclaré deux fois : " + allergen.getCode());
            }
            declared.add(new DishAllergen(dishId, allergen, a.presenceLevel(), a.note()));
        }

        DishDto dish = fetchDish(dishId);
        if (!r.restaurantId().equals(dish.restaurantId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN_NOT_OWNER",
                    "Le plat " + dishId + " n'appartient pas au restaurant " + r.restaurantId());
        }

        Optional<NutritionInfo> existing = infos.findByDishId(dishId);
        NutritionInfo n = existing.orElseGet(NutritionInfo::new);
        n.setDishId(dishId);
        n.setRestaurantId(dish.restaurantId());
        n.setServingSize(r.servingSize());
        n.setCaloriesKcal(r.caloriesKcal());
        n.setProteinGrams(r.proteinGrams());
        n.setCarbohydrateGrams(r.carbohydrateGrams());
        n.setFatGrams(r.fatGrams());
        n.setFiberGrams(r.fiberGrams());
        n.setSodiumMg(r.sodiumMg());
        n.setSource(r.source());
        n.setVerificationStatus(VerificationStatus.UNVERIFIED); // à revalider par un administrateur
        n.setUpdatedAt(Instant.now());
        infos.saveAndFlush(n);

        dishAllergens.deleteForDish(dishId);
        NutritionResponse savedResponse = NutritionResponse.from(n, dishAllergens.saveAll(declared));
        eventPublisher.publishUpdated(savedResponse);
        return new Saved(savedResponse, existing.isEmpty());
    }

    public NutritionResponse verify(Long dishId, VerificationStatus status) {
        NutritionInfo n = find(dishId);
        n.setVerificationStatus(status);
        n.setUpdatedAt(Instant.now());
        NutritionResponse response = NutritionResponse.from(n, dishAllergens.findByDishId(dishId));
        eventPublisher.publishUpdated(response);
        return response;
    }

    /** Suppression via REST (404 si absent). */
    public void delete(Long dishId) {
        infos.delete(find(dishId));
        dishAllergens.deleteForDish(dishId);
    }

    /** Suppression idempotente via événement RabbitMQ DishDeleted. */
    public void deleteIfPresent(Long dishId) {
        infos.findByDishId(dishId).ifPresent(info -> {
            infos.delete(info);
            dishAllergens.deleteForDish(dishId);
        });
    }

    @Transactional(readOnly = true)
    public List<AllergenResponse> allergens() {
        return allergens.findAll(Sort.by("id")).stream()
                .map(a -> new AllergenResponse(a.getCode(), a.getLabel())).toList();
    }

    private DishDto fetchDish(Long dishId) {
        try {
            return remote.call("restaurant-service", () -> restaurantClient.getDish(dishId));
        } catch (FeignException.NotFound e) {
            throw new ApiException(HttpStatus.NOT_FOUND, "DISH_NOT_FOUND", "Plat introuvable : " + dishId);
        }
    }

    private NutritionInfo find(Long dishId) {
        return infos.findByDishId(dishId).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                "NUTRITION_NOT_FOUND", "Aucune fiche nutritionnelle pour le plat " + dishId));
    }

    private Allergen findAllergen(String code) {
        return allergens.findByCode(code.trim().toUpperCase(Locale.ROOT)).orElseThrow(() ->
                new ApiException(HttpStatus.BAD_REQUEST, "UNKNOWN_ALLERGEN", "Allergène inconnu : " + code));
    }
}
