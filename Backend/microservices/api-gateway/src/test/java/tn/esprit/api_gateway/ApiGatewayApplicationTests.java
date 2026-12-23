package tn.esprit.api_gateway;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverter;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"eureka.client.enabled=false"
})
class ApiGatewayApplicationTests {

	@Autowired
	private ApplicationContext context;

	@Autowired
	private ReactiveJwtAuthenticationConverter jwtConverter;

	private WebTestClient webClient;

	@BeforeEach
	void setup() {
		webClient = WebTestClient.bindToApplicationContext(context)
				.apply(springSecurity())
				.configureClient()
				.build();
	}

	@Test
	void sansTokenRetourne401Unauthorized() {
		webClient.get().uri("/api/restaurants")
				.exchange()
				.expectStatus().isUnauthorized();
	}

	@Test
	void swaggerEtHealthAccessiblesSansToken() {
		webClient.get().uri("/swagger-ui.html")
				.exchange()
				.expectStatus().is3xxRedirection();
	}

	@Test
	void tokenSansRoleRetourne403Forbidden() {
		webClient.mutateWith(mockJwt())
				.get().uri("/api/restaurants")
				.exchange()
				.expectStatus().isForbidden();
	}

	@Test
	void roleUserPeutLireMaisPasSupprimerUnUtilisateur() {
		var amineJwt = mockJwt().authorities(new SimpleGrantedAuthority("ROLE_user"));

		// Lecture autorisée par la sécurité (pas de 401/403 ; 503 attendu car pas de backend démarré en test)
		webClient.mutateWith(amineJwt)
				.get().uri("/nutrition/allergens")
				.exchange()
				.expectStatus().is5xxServerError();

		// Suppression refusée -> 403 Forbidden
		webClient.mutateWith(amineJwt)
				.delete().uri("/users/1")
				.exchange()
				.expectStatus().isForbidden();
	}

	@Test
	void roleAdminEstAutorisePourSuppression() {
		var ahmedJwt = mockJwt().authorities(new SimpleGrantedAuthority("ROLE_admin"));

		// Autorisé par la sécurité (passe le filtre Spring Security et tente de router vers user-service)
		webClient.mutateWith(ahmedJwt)
				.delete().uri("/users/1")
				.exchange()
				.expectStatus().is5xxServerError();
	}

	@Test
	void convertisseurLitLesRolesKeycloakDansResourceAccess() {
		Jwt jwt = Jwt.withTokenValue("token")
				.header("alg", "RS256")
				.claim("preferred_username", "ahmed")
				.claim("resource_access", Map.of("apiGateway", Map.of("roles", List.of("admin", "ADMIN"))))
				.issuedAt(Instant.now())
				.expiresAt(Instant.now().plusSeconds(300))
				.build();

		var auth = jwtConverter.convert(jwt).block();
		assertThat(auth).isNotNull();
		assertThat(auth.getAuthorities())
				.extracting("authority")
				.containsExactlyInAnyOrder("ROLE_admin", "ROLE_ADMIN");
	}
}
