package tn.esprit.contratservice.client;

import feign.codec.ErrorDecoder;
import org.springframework.context.annotation.Bean;
import tn.esprit.contratservice.exception.ResourceNotFoundException;

/**
 * Configuration propre a ClientServiceClient.
 * Volontairement PAS annotee @Configuration : elle ne s'applique qu'a ce client Feign.
 */
public class ClientServiceClientConfig {

    /** 404 = client inconnu (erreur metier) ; le reste (5xx...) = client-service en echec. */
    @Bean
    ErrorDecoder clientServiceErrorDecoder() {
        ErrorDecoder defaultDecoder = new ErrorDecoder.Default();
        return (methodKey, response) -> response.status() == 404
                ? new ResourceNotFoundException("Client inconnu dans client-service")
                : defaultDecoder.decode(methodKey, response);
    }
}