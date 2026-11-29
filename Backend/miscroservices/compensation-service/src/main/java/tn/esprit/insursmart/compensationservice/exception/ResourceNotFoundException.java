package tn.esprit.insursmart.compensationservice.exception;

/** Ressource introuvable (404). */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
