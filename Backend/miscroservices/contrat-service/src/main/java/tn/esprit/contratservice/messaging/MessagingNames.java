package tn.esprit.contratservice.messaging;

/** Noms RabbitMQ du dossier technique : exchange commun, routing keys de contract-service. */
public final class MessagingNames {

    public static final String EXCHANGE = "insursmart.events";
    public static final String PRODUCER = "contract-service";

    public static final String SUBSCRIPTION_REQUESTED = "subscription.requested";
    public static final String CONTRACT_ACTIVATED = "contract.activated";

    /** File destinee a notification-service (consommateur des evenements contrat). */
    public static final String NOTIFICATION_QUEUE = "notification.contract-events";

    private MessagingNames() {
    }
}