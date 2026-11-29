package tn.esprit.insursmart.compensationservice.messaging;

/** Noms RabbitMQ fixes par le dossier technique (section 06) : ils font reference pour toute l'equipe. */
public final class MessagingNames {

    /** Exchange commun, type topic, durable. */
    public static final String EXCHANGE = "insursmart.events";

    public static final String PRODUCER = "compensation-service";

    // Routing keys
    public static final String CLAIM_APPROVED = "claim.approved";
    public static final String COMPENSATION_CREATED = "compensation.created";
    public static final String COMPENSATION_PAID = "compensation.paid";

    // Files propres a compensation-service
    /** File durable abonnee a claim.approved. */
    public static final String CLAIM_APPROVED_QUEUE = "compensation.claim-approved";
    /** Messages en attente d'un nouvel essai (TTL par message, puis retour dans la file principale). */
    public static final String CLAIM_APPROVED_RETRY_QUEUE = "compensation.claim-approved.retry";
    /** Messages definitivement en echec, a analyser ou rejouer a la main. */
    public static final String CLAIM_APPROVED_DLQ = "compensation.claim-approved.dlq";

    /** En-tete AMQP qui compte les echecs deja subis par un message. */
    public static final String RETRY_COUNT_HEADER = "x-retry-count";
    /** En-tete AMQP qui explique pourquoi un message est parti en DLQ. */
    public static final String FAILURE_REASON_HEADER = "x-failure-reason";

    private MessagingNames() {
    }
}
