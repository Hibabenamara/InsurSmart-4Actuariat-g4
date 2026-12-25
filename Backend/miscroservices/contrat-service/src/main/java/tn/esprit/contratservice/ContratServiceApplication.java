package tn.esprit.contratservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

@EnableDiscoveryClient
@EnableFeignClients   // active les clients OpenFeign (S1 -> client-service)
@SpringBootApplication
public class ContratServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ContratServiceApplication.class, args);
    }

}