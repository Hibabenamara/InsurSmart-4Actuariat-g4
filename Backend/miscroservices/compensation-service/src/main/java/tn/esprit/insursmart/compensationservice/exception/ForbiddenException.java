package tn.esprit.insursmart.compensationservice.exception;

/** Role insuffisant ou ressource d'un autre client (403). */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
