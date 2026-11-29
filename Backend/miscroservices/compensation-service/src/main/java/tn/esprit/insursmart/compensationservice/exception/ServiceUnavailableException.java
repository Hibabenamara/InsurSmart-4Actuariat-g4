package tn.esprit.insursmart.compensationservice.exception;

/** Service appele indisponible : contract-service ne repond pas (503). */
public class ServiceUnavailableException extends RuntimeException {

    public ServiceUnavailableException(String message) {
        super(message);
    }
}
