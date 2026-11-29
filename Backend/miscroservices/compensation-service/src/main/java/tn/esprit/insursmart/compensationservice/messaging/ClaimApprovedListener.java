package tn.esprit.insursmart.compensationservice.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import tn.esprit.insursmart.compensationservice.exception.BadRequestException;
import tn.esprit.insursmart.compensationservice.exception.ResourceNotFoundException;
import tn.esprit.insursmart.compensationservice.exception.ServiceUnavailableException;
import tn.esprit.insursmart.compensationservice.service.CompensationService;
import tools.jackson.databind.json.JsonMapper;

import static tn.esprit.insursmart.compensationservice.messaging.MessagingNames.*;

/**
 * Consommateur de claim.approved : la seule facon de creer une indemnisation.
 * <ul>
 *   <li>Idempotent : un sinistre deja indemnise est ignore (claimId unique).</li>
 *   <li>contract-service indisponible : le calcul est reporte, le message est rejoue apres 2 s puis 4 s,
 *       et part en DLQ apres le 3e echec. claim-service n'est jamais bloque.</li>
 *   <li>Message illisible, contrat inconnu, contrat sans garantie : inutile de rejouer, DLQ directement.</li>
 * </ul>
 * Accepte l'enveloppe commune du dossier ({eventId, eventType, ..., payload}) ou un payload seul.
 */
@Slf4j
@Component
public class ClaimApprovedListener {

    private final CompensationService compensationService;
    private final RabbitTemplate rabbitTemplate;
    private final JsonMapper jsonMapper;
    private final int maxAttempts;
    private final long initialDelayMs;

    public ClaimApprovedListener(CompensationService compensationService,
                                 RabbitTemplate rabbitTemplate,
                                 JsonMapper jsonMapper,
                                 @Value("${compensation.retry.max-attempts:3}") int maxAttempts,
                                 @Value("${compensation.retry.initial-delay-ms:2000}") long initialDelayMs) {
        this.compensationService = compensationService;
        this.rabbitTemplate = rabbitTemplate;
        this.jsonMapper = jsonMapper;
        this.maxAttempts = maxAttempts;
        this.initialDelayMs = initialDelayMs;
    }

    /** Enveloppe entrante : seuls les champs utiles sont lus. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record IncomingEnvelope(String eventId, String eventType, ClaimApprovedPayload payload) {
    }

    @RabbitListener(queues = CLAIM_APPROVED_QUEUE)
    public void onClaimApproved(Message message) {
        ClaimApprovedPayload claim;
        try {
            claim = parse(message);
        } catch (RuntimeException e) {
            sendToDeadLetter(message, "Message illisible : " + e.getMessage());
            return;
        }
        String missing = claim.missingField();
        if (missing != null) {
            sendToDeadLetter(message, "Champ obligatoire manquant dans claim.approved : " + missing);
            return;
        }

        try {
            compensationService.createFromApprovedClaim(claim);
        } catch (DataIntegrityViolationException e) {
            // Deux livraisons simultanees du meme sinistre : la contrainte d'unicite a joue, rien a faire.
            log.info("Sinistre {} deja indemnise (livraison concurrente) : message ignore", claim.claimId());
        } catch (ServiceUnavailableException e) {
            retryLaterOrDeadLetter(message, e.getMessage());
        } catch (ResourceNotFoundException | BadRequestException e) {
            sendToDeadLetter(message, e.getMessage());
        }
    }

    private ClaimApprovedPayload parse(Message message) {
        byte[] body = message.getBody();
        IncomingEnvelope envelope = jsonMapper.readValue(body, IncomingEnvelope.class);
        if (envelope.payload() != null) {
            log.debug("claim.approved recu (eventId={})", envelope.eventId());
            return envelope.payload();
        }
        return jsonMapper.readValue(body, ClaimApprovedPayload.class);
    }

    private void retryLaterOrDeadLetter(Message message, String reason) {
        int failures = retryCount(message) + 1;
        if (failures >= maxAttempts) {
            sendToDeadLetter(message, "Echec apres " + failures + " tentatives : " + reason);
            return;
        }
        long delay = initialDelayMs * (1L << (failures - 1));
        Message retry = MessageBuilder.fromMessage(message)
                .setHeader(RETRY_COUNT_HEADER, failures)
                .setExpiration(String.valueOf(delay))
                .build();
        rabbitTemplate.send("", CLAIM_APPROVED_RETRY_QUEUE, retry);
        log.warn("claim.approved en echec ({}), nouvel essai {}/{} dans {} ms", reason, failures + 1, maxAttempts, delay);
    }

    private void sendToDeadLetter(Message message, String reason) {
        String shortReason = reason == null ? "inconnue" : reason.length() > 500 ? reason.substring(0, 500) : reason;
        Message dead = MessageBuilder.fromMessage(message)
                .setHeader(FAILURE_REASON_HEADER, shortReason)
                .build();
        rabbitTemplate.send("", CLAIM_APPROVED_DLQ, dead);
        log.error("claim.approved place en DLQ ({}) : {}", CLAIM_APPROVED_DLQ, shortReason);
    }

    private static int retryCount(Message message) {
        Object value = message.getMessageProperties().getHeader(RETRY_COUNT_HEADER);
        return value instanceof Number n ? n.intValue() : 0;
    }
}
