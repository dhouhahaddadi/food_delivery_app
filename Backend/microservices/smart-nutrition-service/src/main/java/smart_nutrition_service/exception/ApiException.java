package smart_nutrition_service.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/** Erreur métier : statut HTTP + code stable (DISH_NOT_FOUND, UNKNOWN_ALLERGEN...). */
@Getter
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }
}
