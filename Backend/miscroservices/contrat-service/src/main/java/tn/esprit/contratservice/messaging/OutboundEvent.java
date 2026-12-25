package tn.esprit.contratservice.messaging;

import tn.esprit.contratservice.entity.Contract;
import tn.esprit.contratservice.entity.SubscriptionRequest;

/** Evenement a publier APRES le commit de la transaction locale. */
public record OutboundEvent(String routingKey, ContractEventPayload payload) {

    public static OutboundEvent subscriptionRequested(SubscriptionRequest s) {
        return new OutboundEvent(MessagingNames.SUBSCRIPTION_REQUESTED, new ContractEventPayload(
                s.getId(), null, s.getUserId(), s.getInsuranceType().getName(), null, s.getStatus().name()));
    }

    public static OutboundEvent contractActivated(Contract c, Long subscriptionId) {
        return new OutboundEvent(MessagingNames.CONTRACT_ACTIVATED, new ContractEventPayload(
                subscriptionId, c.getId(), c.getUserId(), null, c.getPolicyNumber(), c.getStatus().name()));
    }
}