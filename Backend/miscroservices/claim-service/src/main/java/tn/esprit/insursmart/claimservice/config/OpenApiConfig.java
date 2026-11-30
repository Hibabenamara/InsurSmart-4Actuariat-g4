package tn.esprit.insursmart.claimservice.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(title = "Claim Service API", version = "1.0"),
        servers = @Server(url = "/", description = "Via la Gateway")
)
public class OpenApiConfig {
}