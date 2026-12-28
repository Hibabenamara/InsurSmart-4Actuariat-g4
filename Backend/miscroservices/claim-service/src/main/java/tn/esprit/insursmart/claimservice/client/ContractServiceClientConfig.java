package tn.esprit.insursmart.claimservice.client;

import feign.codec.ErrorDecoder;
import org.springframework.context.annotation.Bean;
import tn.esprit.insursmart.claimservice.exception.ResourceNotFoundException;

/**
 * Configuration propre a ContractServiceClient.
 * Volontairement sans @Configuration afin de ne pas s'appliquer a tous les clients Feign.
 */
public class ContractServiceClientConfig {

    @Bean
    ErrorDecoder contractServiceErrorDecoder() {
        ErrorDecoder defaultDecoder = new ErrorDecoder.Default();
        return (methodKey, response) -> response.status() == 404
                ? new ResourceNotFoundException("Contrat introuvable")
                : defaultDecoder.decode(methodKey, response);
    }
}
