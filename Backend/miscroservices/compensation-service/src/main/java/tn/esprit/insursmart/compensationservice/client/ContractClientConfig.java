package tn.esprit.insursmart.compensationservice.client;

import feign.RequestInterceptor;
import feign.codec.ErrorDecoder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import tn.esprit.insursmart.compensationservice.config.Roles;
import tn.esprit.insursmart.compensationservice.exception.ResourceNotFoundException;

/**
 * Configuration propre au client ContractClient.
 * Volontairement PAS annotee @Configuration : sinon elle s'appliquerait a tous les clients Feign.
 */
public class ContractClientConfig {

    /**
     * contract-service identifie l'appelant par X-User-Id / X-User-Role (convention S5).
     * Un appel declenche par claim.approved ne porte aucun utilisateur : le service s'identifie
     * lui-meme avec un role de lecture des contrats. A remplacer par un jeton de service en S8 (Keycloak).
     */
    @Bean
    RequestInterceptor serviceIdentityInterceptor(
            @Value("${compensation.contract-client.user-id:compensation-service}") String userId,
            @Value("${compensation.contract-client.role:" + Roles.AGENT + "}") String role) {
        return template -> template
                .header(Roles.USER_ID_HEADER, userId)
                .header(Roles.USER_ROLE_HEADER, role);
    }

    /** 404 = contrat inconnu : erreur definitive. Le reste (5xx, 403...) = contract-service en echec. */
    @Bean
    ErrorDecoder contractErrorDecoder() {
        ErrorDecoder defaultDecoder = new ErrorDecoder.Default();
        return (methodKey, response) -> response.status() == 404
                ? new ResourceNotFoundException("Contrat introuvable dans contract-service : " + response.request().url())
                : defaultDecoder.decode(methodKey, response);
    }
}
