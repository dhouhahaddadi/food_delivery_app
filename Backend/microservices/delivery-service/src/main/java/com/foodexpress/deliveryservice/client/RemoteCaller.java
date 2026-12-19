package com.foodexpress.deliveryservice.client;

import feign.FeignException;
import feign.codec.DecodeException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Component;
import com.foodexpress.deliveryservice.exception.BadGatewayException;
import com.foodexpress.deliveryservice.exception.ServiceUnavailableException;

import java.util.function.Supplier;

/**
 * Point de passage unique des appels OpenFeign : circuit breaker et traduction des erreurs distantes.
 * <ul>
 *   <li>404 et 409 : réponses métier, laissées à l'appelant (FeignException.NotFound / Conflict) ;</li>
 *   <li>service arrêté, absent d'Eureka, trop lent, en erreur 5xx ou circuit ouvert : 503 ;</li>
 *   <li>réponse illisible ou requête refusée par le service distant : 502.</li>
 * </ul>
 */
@Component
public class RemoteCaller {

    private final CircuitBreakerFactory<?, ?> circuitBreakers;

    public RemoteCaller(CircuitBreakerFactory<?, ?> circuitBreakers) {
        this.circuitBreakers = circuitBreakers;
    }

    public <T> T call(String service, Supplier<T> request) {
        return circuitBreakers.create(service).run(request, error -> {
            throw translate(service, error);
        });
    }

    private RuntimeException translate(String service, Throwable error) {
        if (error instanceof FeignException.NotFound || error instanceof FeignException.Conflict) {
            return (FeignException) error;
        }
        if (error instanceof DecodeException || error instanceof FeignException.FeignClientException) {
            return new BadGatewayException("Réponse inattendue de " + service);
        }
        if (error instanceof FeignException || error instanceof CallNotPermittedException) {
            return new ServiceUnavailableException(service + " est indisponible, réessayez plus tard");
        }
        return error instanceof RuntimeException known ? known : new IllegalStateException(error);
    }
}
