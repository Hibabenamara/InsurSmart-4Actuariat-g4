package tn.esprit.insursmart.claimservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

/** Propriete du Config Server, relue apres POST /actuator/refresh. */
@Component
@RefreshScope
public class ClaimSettings {

    @Value("${insursmart.claim.welcome-message:Hello I'm Claim Service}")
    private String welcomeMessage;

    public String welcomeMessage() {
        return welcomeMessage;
    }
}
