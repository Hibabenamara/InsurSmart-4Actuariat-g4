package tn.esprit.insursmart.compensationservice.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI compensationOpenApi(@Value("${server.port:8084}") String port) {
        return new OpenAPI()
                .info(new Info()
                        .title("Compensation Microservice API")
                        .version("1.0.0")
                        .description("Indemnisations InsurSmart : calcul automatique a partir de l'evenement claim.approved "
                                + "(approvedAmount = min(max(0, montant reclame - franchise), plafond)), historique des calculs, "
                                + "validation et paiement simule. Identite via les en-tetes X-User-Id / X-User-Role "
                                + "(CLIENT, AGENT, ADMIN) en attendant Keycloak.")
                        .contact(new Contact().name("Aziz Jouini")))
                .servers(List.of(new Server().url("http://localhost:" + port).description("Local")));
    }
}
