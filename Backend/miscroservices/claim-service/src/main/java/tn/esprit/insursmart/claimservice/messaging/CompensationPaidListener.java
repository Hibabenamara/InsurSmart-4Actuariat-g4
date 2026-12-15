package tn.esprit.insursmart.claimservice.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.insursmart.claimservice.exception.InvalidStatusTransitionException;
import tn.esprit.insursmart.claimservice.exception.ResourceNotFoundException;
import tn.esprit.insursmart.claimservice.service.ClaimService;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static tn.esprit.insursmart.claimservice.messaging.MessagingNames.COMPENSATION_PAID_QUEUE;

/** Passe le sinistre a PAID quand compensation-service publie compensation.paid. Idempotent. */
@Slf4j
@Component
@RequiredArgsConstructor
public class CompensationPaidListener {

    private final ClaimService claimService;
    private final JsonMapper jsonMapper;

    @RabbitListener(queues = COMPENSATION_PAID_QUEUE)
    public void onCompensationPaid(Message message) {
        Long claimId = readClaimId(message.getBody());
        if (claimId == null) {
            log.error("compensation.paid ignore : claimId absent");
            return;
        }
        try {
            claimService.markPaid(claimId);
        } catch (ResourceNotFoundException | InvalidStatusTransitionException e) {
            log.warn("compensation.paid pour le sinistre {} ignore : {}", claimId, e.getMessage());
        }
    }

    private Long readClaimId(byte[] body) {
        try {
            JsonNode root = jsonMapper.readTree(body);
            JsonNode payload = root.path("payload");
            JsonNode source = payload.isObject() ? payload : root;
            JsonNode claimId = source.get("claimId");
            if (claimId == null || claimId.isNull()) {
                return null;
            }
            return claimId.asLong();
        } catch (RuntimeException e) {
            log.error("compensation.paid ignore : JSON invalide ({})", e.getMessage());
            return null;
        }
    }
}
