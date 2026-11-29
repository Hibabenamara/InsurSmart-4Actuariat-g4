package tn.esprit.insursmart.compensationservice.exception;

/** Requete invalide au regard des regles metier (400). */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
