package tn.esprit.insursmart.compensationservice.exception;

/** Conflit avec l'etat courant, par exemple une transition de statut interdite (409). */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
