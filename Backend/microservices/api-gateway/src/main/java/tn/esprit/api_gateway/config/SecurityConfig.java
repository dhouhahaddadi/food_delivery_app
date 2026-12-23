package tn.esprit.api_gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import reactor.core.publisher.Flux;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Configuration de sécurité OAuth2 / JWT (Keycloak) au niveau de l'API Gateway.
 * Lit les rôles dans resource_access.apiGateway.roles (et realm_access.roles en secours)
 * puis applique les autorisations par route et méthode HTTP.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .authorizeExchange(exchanges -> exchanges
                        // Infrastructure, documentation Swagger et santé publique
                        .pathMatchers(
                                "/eureka/**",
                                "/actuator/health",
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/v3/api-docs/**",
                                "/webjars/**"
                        ).permitAll()

                        // Lecture (GET) autorisée aux utilisateurs authentifiés (client, restaurant, livreur, admin)
                        .pathMatchers(HttpMethod.GET,
                                "/api/restaurants/**", "/api/menus/**", "/api/categories/**", "/api/dishes/**",
                                "/nutrition/**", "/food-waste/**",
                                "/recommendations/**", "/interactions/**", "/preferences/**",
                                "/orders/**", "/payments/**", "/deliveries/**", "/couriers/**", "/users/**"
                        ).hasAnyRole("user", "admin", "CUSTOMER", "RESTAURANT", "DRIVER", "ADMIN")

                        // Validation de fiche nutritionnelle réservée à l'administrateur
                        .pathMatchers(HttpMethod.PATCH, "/nutrition/dishes/*/verification")
                        .hasAnyRole("admin", "ADMIN")

                        // Gestion catalogue, fiches nutritionnelles et offres anti-gaspillage : restaurateur ou admin
                        .pathMatchers("/api/restaurants/**", "/api/menus/**", "/api/categories/**", "/api/dishes/**")
                        .hasAnyRole("RESTAURANT", "admin", "ADMIN")
                        .pathMatchers(HttpMethod.PUT, "/nutrition/dishes/*")
                        .hasAnyRole("RESTAURANT", "admin", "ADMIN")
                        .pathMatchers(HttpMethod.DELETE, "/nutrition/dishes/*")
                        .hasAnyRole("RESTAURANT", "admin", "ADMIN")
                        .pathMatchers("/food-waste/**")
                        .hasAnyRole("RESTAURANT", "admin", "ADMIN")

                        // Parcours client (panier, commande, paiement, interactions, préférences)
                        .pathMatchers("/orders/**", "/payments/**", "/interactions/**", "/preferences/**")
                        .hasAnyRole("CUSTOMER", "user", "admin", "ADMIN")

                        // Suivi et mise à jour des livraisons : livreur ou admin
                        .pathMatchers("/deliveries/**", "/couriers/**")
                        .hasAnyRole("DRIVER", "admin", "ADMIN")

                        // Suppression / administration des comptes
                        .pathMatchers(HttpMethod.DELETE, "/users/**")
                        .hasAnyRole("admin", "ADMIN")
                        .pathMatchers("/users/**")
                        .hasAnyRole("user", "admin", "CUSTOMER", "RESTAURANT", "DRIVER", "ADMIN")

                        .anyExchange().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtConverter()))
                )
                .build();
    }

    @Bean
    @SuppressWarnings("unchecked")
    public ReactiveJwtAuthenticationConverter jwtConverter() {
        ReactiveJwtAuthenticationConverter converter = new ReactiveJwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Set<String> roles = new LinkedHashSet<>();

            Map<String, Object> resourceAccess = jwt.getClaim("resource_access");
            if (resourceAccess != null && resourceAccess.get("apiGateway") instanceof Map<?, ?> clientMap) {
                Object clientRoles = clientMap.get("roles");
                if (clientRoles instanceof Collection<?> list) {
                    list.forEach(r -> roles.add(String.valueOf(r)));
                }
            }

            Map<String, Object> realmAccess = jwt.getClaim("realm_access");
            if (realmAccess != null && realmAccess.get("roles") instanceof Collection<?> list) {
                list.forEach(r -> roles.add(String.valueOf(r)));
            }

            return Flux.fromIterable(roles)
                    .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role));
        });
        return converter;
    }
}
