package tn.esprit.insursmart.claimservice.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Claim Service API",
                version = "1.0",
                description = "Microservice de gestion des sinistres InsurSmart (CRUD complet, pièces jointes, "
                        + "workflow PENDING → UNDER_REVIEW → APPROVED/REJECTED → PAID). "
                        + "Sécurisé par Keycloak (JWT Bearer, rôles CLIENT / AGENT / ADMIN). "
                        + "Communication synchrone S2 via OpenFeign + Resilience4j vers contract-service, "
                        + "et asynchrone via RabbitMQ (insursmart.events).",
                contact = @Contact(name = "InsurSmart 4Actuariat G4")
        ),
        servers = @Server(url = "/", description = "Via l'API Gateway (http://localhost:8086)")
)
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        description = "Jeton d'accès Keycloak (realm insursmart) — coller le token sans le préfixe 'Bearer '"
)
public class OpenApiConfig {
}
