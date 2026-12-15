package tn.esprit.insursmart.claimservice.messaging;

/** Noms RabbitMQ du dossier technique : exchange commun, routing keys de claim-service. */
public final class MessagingNames {

    public static final String EXCHANGE = "insursmart.events";
    public static final String PRODUCER = "claim-service";

    public static final String CLAIM_CREATED = "claim.created";
    public static final String CLAIM_APPROVED = "claim.approved";
    public static final String CLAIM_REJECTED = "claim.rejected";
    public static final String COMPENSATION_PAID = "compensation.paid";

    /** File propre a claim-service, abonnee a compensation.paid. */
    public static final String COMPENSATION_PAID_QUEUE = "claim.compensation-paid";

    private MessagingNames() {
    }
}
