package tn.esprit.insursmart.compensationservice;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tn.esprit.insursmart.compensationservice.client.ContractClient;
import tn.esprit.insursmart.compensationservice.client.ContractView;
import tn.esprit.insursmart.compensationservice.client.GuaranteeView;
import tn.esprit.insursmart.compensationservice.exception.ResourceNotFoundException;
import tn.esprit.insursmart.compensationservice.messaging.ClaimApprovedListener;
import tn.esprit.insursmart.compensationservice.repository.CompensationRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static tn.esprit.insursmart.compensationservice.messaging.MessagingNames.*;

/**
 * Parcours complet sur H2 : claim.approved -> calcul -> compensation.created -> validation -> paiement
 * -> compensation.paid. contract-service (Feign) et RabbitMQ (RabbitTemplate) sont simules.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CompensationApiIntegrationTest {

    private static final String OWNER = "abc-123";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ClaimApprovedListener listener;
    @Autowired
    private CompensationRepository repository;
    @Autowired
    private JsonMapper jsonMapper;

    @MockitoBean
    private ContractClient contractClient;
    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @BeforeEach
    void contractServiceAnswers() {
        when(contractClient.getContract(102L)).thenReturn(autoContract());
    }

    // ------------------------------------------------------------------ helpers

    private static ContractView autoContract() {
        return new ContractView(102L, OWNER, "ACTIVE", List.of(
                new GuaranteeView(1L, "Dommages collision", new BigDecimal("5000.00"), new BigDecimal("200.00")),
                new GuaranteeView(2L, "Vol et incendie", new BigDecimal("15000.00"), new BigDecimal("500.00"))));
    }

    private static String claimApproved(long claimId, String damage) {
        return """
                {"eventId":"evt-%d","eventType":"claim.approved","occurredAt":"2026-11-06T10:15:00Z",
                 "producer":"claim-service",
                 "payload":{"claimId":%d,"userId":"%s","contractId":102,"estimatedDamage":%s}}
                """.formatted(claimId, claimId, OWNER, damage);
    }

    private static Message message(String json) {
        return new Message(json.getBytes(StandardCharsets.UTF_8), new MessageProperties());
    }

    private long receiveClaimApproved(long claimId) {
        listener.onClaimApproved(message(claimApproved(claimId, "1800.00")));
        return repository.findByClaimId(claimId).orElseThrow().getId();
    }

    private static MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder req, String userId, String role) {
        return req.header("X-User-Id", userId).header("X-User-Role", role);
    }

    private static String statusBody(String status, String reason) {
        return reason == null ? "{\"status\":\"%s\"}".formatted(status)
                : "{\"status\":\"%s\",\"reason\":\"%s\"}".formatted(status, reason);
    }

    /** Messages envoyes sur insursmart.events avec la routing key donnee. */
    private List<JsonNode> published(String routingKey) {
        ArgumentCaptor<Message> captor = ArgumentCaptor.forClass(Message.class);
        verify(rabbitTemplate, atLeast(0)).send(eq(EXCHANGE), eq(routingKey), captor.capture());
        return captor.getAllValues().stream().map(m -> jsonMapper.readTree(m.getBody())).toList();
    }

    private Message sentTo(String queue) {
        ArgumentCaptor<Message> captor = ArgumentCaptor.forClass(Message.class);
        verify(rabbitTemplate).send(eq(""), eq(queue), captor.capture());
        return captor.getValue();
    }

    // ------------------------------------------------------------------ claim.approved

    @Test
    void claimApprovedCreatesCompensationAndPublishesCreated() throws Exception {
        listener.onClaimApproved(message(claimApproved(501, "1800.00")));

        mvc.perform(as(get("/api/compensations/claim/501"), OWNER, "CLIENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claimId").value(501))
                .andExpect(jsonPath("$.userId").value(OWNER))
                .andExpect(jsonPath("$.contractId").value(102))
                .andExpect(jsonPath("$.claimedAmount").value(1800.00))
                .andExpect(jsonPath("$.deductible").value(200.00))
                .andExpect(jsonPath("$.coverageLimit").value(5000.00))
                .andExpect(jsonPath("$.approvedAmount").value(1600.00))
                .andExpect(jsonPath("$.status").value("CALCULATED"));

        List<JsonNode> events = published(COMPENSATION_CREATED);
        assertThat(events).hasSize(1);
        JsonNode event = events.get(0);
        assertThat(event.get("eventType").asString()).isEqualTo("compensation.created");
        assertThat(event.get("producer").asString()).isEqualTo("compensation-service");
        assertThat(event.get("eventId").asString()).isNotBlank();
        assertThat(event.get("payload").get("claimId").asLong()).isEqualTo(501);
        assertThat(event.get("payload").get("userId").asString()).isEqualTo(OWNER);
        assertThat(event.get("payload").get("approvedAmount").decimalValue()).isEqualByComparingTo("1600.00");
    }

    @Test
    void sameClaimApprovedTwice_createsOnlyOneCompensation() {
        listener.onClaimApproved(message(claimApproved(501, "1800.00")));
        listener.onClaimApproved(message(claimApproved(501, "1800.00")));

        assertThat(repository.count()).isEqualTo(1);
        assertThat(published(COMPENSATION_CREATED)).hasSize(1);
        verify(contractClient, times(1)).getContract(102L);
    }

    @Test
    void payloadWithoutEnvelope_isAccepted() {
        listener.onClaimApproved(message("""
                {"claimId":7,"userId":"abc-123","contractId":102,"estimatedDamage":300}"""));

        assertThat(repository.findByClaimId(7L)).hasValueSatisfying(
                c -> assertThat(c.getApprovedAmount()).isEqualByComparingTo("100.00"));
    }

    @Test
    void contractServiceDown_schedulesRetryWithBackoff() {
        when(contractClient.getContract(102L)).thenThrow(new RuntimeException("Connection refused"));

        listener.onClaimApproved(message(claimApproved(501, "1800.00")));

        Message retry = sentTo(CLAIM_APPROVED_RETRY_QUEUE);
        assertThat(retry.getMessageProperties().<Integer>getHeader(RETRY_COUNT_HEADER)).isEqualTo(1);
        assertThat(retry.getMessageProperties().getExpiration()).isEqualTo("2000");
        assertThat(repository.count()).isZero();
        assertThat(published(COMPENSATION_CREATED)).isEmpty();
    }

    @Test
    void contractServiceDown_thirdFailureGoesToDeadLetterQueue() {
        when(contractClient.getContract(102L)).thenThrow(new RuntimeException("Connection refused"));
        Message secondRetry = message(claimApproved(501, "1800.00"));
        secondRetry.getMessageProperties().setHeader(RETRY_COUNT_HEADER, 2);

        listener.onClaimApproved(secondRetry);

        Message dead = sentTo(CLAIM_APPROVED_DLQ);
        assertThat(dead.getMessageProperties().<String>getHeader(FAILURE_REASON_HEADER)).contains("3 tentatives");
        verify(rabbitTemplate, never()).send(eq(""), eq(CLAIM_APPROVED_RETRY_QUEUE), any(Message.class));
    }

    @Test
    void unknownContract_goesStraightToDeadLetterQueue() {
        when(contractClient.getContract(102L)).thenThrow(new ResourceNotFoundException("Contrat introuvable"));

        listener.onClaimApproved(message(claimApproved(501, "1800.00")));

        assertThat(sentTo(CLAIM_APPROVED_DLQ).getMessageProperties().<String>getHeader(FAILURE_REASON_HEADER))
                .contains("Contrat introuvable");
        assertThat(repository.count()).isZero();
    }

    @Test
    void malformedOrIncompleteMessages_goToDeadLetterQueue() {
        listener.onClaimApproved(message("{not json"));
        listener.onClaimApproved(message("""
                {"eventId":"x","payload":{"claimId":9,"userId":"abc-123","contractId":102}}"""));

        ArgumentCaptor<Message> captor = ArgumentCaptor.forClass(Message.class);
        verify(rabbitTemplate, times(2)).send(eq(""), eq(CLAIM_APPROVED_DLQ), captor.capture());
        assertThat(captor.getAllValues().get(1).getMessageProperties().<String>getHeader(FAILURE_REASON_HEADER))
                .contains("estimatedDamage");
        assertThat(repository.count()).isZero();
    }

    // ------------------------------------------------------------------ consultation et droits

    @Test
    void ownerAndStaffCanRead_otherClientsCannot() throws Exception {
        long id = receiveClaimApproved(501);

        mvc.perform(as(get("/api/compensations/" + id), OWNER, "CLIENT")).andExpect(status().isOk());
        mvc.perform(as(get("/api/compensations/" + id), "agent-1", "AGENT")).andExpect(status().isOk());
        mvc.perform(as(get("/api/compensations/" + id), "intrus", "CLIENT"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Forbidden"));
        mvc.perform(as(get("/api/compensations/claim/501"), "intrus", "CLIENT")).andExpect(status().isForbidden());
        mvc.perform(as(get("/api/compensations/user/" + OWNER), "intrus", "CLIENT")).andExpect(status().isForbidden());
        mvc.perform(as(get("/api/compensations/user/" + OWNER), OWNER, "CLIENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void unknownIds_return404() throws Exception {
        mvc.perform(as(get("/api/compensations/999"), "agent-1", "AGENT"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
        mvc.perform(as(get("/api/compensations/claim/999"), "agent-1", "AGENT")).andExpect(status().isNotFound());
        mvc.perform(as(get("/api/compensations/999/calculations"), "agent-1", "AGENT")).andExpect(status().isNotFound());
    }

    @Test
    void filteredListIsForStaffOnly() throws Exception {
        receiveClaimApproved(501);
        receiveClaimApproved(502);

        mvc.perform(as(get("/api/compensations"), OWNER, "CLIENT")).andExpect(status().isForbidden());
        mvc.perform(as(get("/api/compensations"), "admin-1", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(as(get("/api/compensations?status=CALCULATED"), "agent-1", "AGENT"))
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(as(get("/api/compensations?status=PAID"), "agent-1", "AGENT"))
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(as(get("/api/compensations?status=UNKNOWN"), "agent-1", "AGENT"))
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------ statut et paiement simule

    @Test
    void agentValidatesThenPays_publishesCompensationPaid() throws Exception {
        long id = receiveClaimApproved(501);

        mvc.perform(as(patch("/api/compensations/" + id + "/status"), "agent-1", "AGENT")
                        .contentType(MediaType.APPLICATION_JSON).content(statusBody("APPROVED", "Dossier complet")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.statusReason").value("Dossier complet"));
        assertThat(published(COMPENSATION_PAID)).isEmpty();

        mvc.perform(as(patch("/api/compensations/" + id + "/status"), "agent-1", "AGENT")
                        .contentType(MediaType.APPLICATION_JSON).content(statusBody("PAID", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.paidAt").isNotEmpty());

        List<JsonNode> paid = published(COMPENSATION_PAID);
        assertThat(paid).hasSize(1);
        assertThat(paid.get(0).get("payload").get("claimId").asLong()).isEqualTo(501);
        assertThat(paid.get(0).get("payload").get("userId").asString()).isEqualTo(OWNER);
        assertThat(paid.get(0).get("payload").get("status").asString()).isEqualTo("PAID");
    }

    @Test
    void forbiddenTransitions_return409() throws Exception {
        long id = receiveClaimApproved(501);
        String url = "/api/compensations/" + id + "/status";

        // CALCULATED -> PAID sans validation
        mvc.perform(as(patch(url), "agent-1", "AGENT").contentType(MediaType.APPLICATION_JSON).content(statusBody("PAID", null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Transition interdite : CALCULATED -> PAID"));
        // meme statut
        mvc.perform(as(patch(url), "agent-1", "AGENT").contentType(MediaType.APPLICATION_JSON).content(statusBody("CALCULATED", null)))
                .andExpect(status().isConflict());

        mvc.perform(as(patch(url), "agent-1", "AGENT").contentType(MediaType.APPLICATION_JSON).content(statusBody("APPROVED", null)))
                .andExpect(status().isOk());
        mvc.perform(as(patch(url), "agent-1", "AGENT").contentType(MediaType.APPLICATION_JSON).content(statusBody("PAID", null)))
                .andExpect(status().isOk());
        // PAID est definitif
        mvc.perform(as(patch(url), "agent-1", "AGENT").contentType(MediaType.APPLICATION_JSON).content(statusBody("CANCELLED", "Erreur")))
                .andExpect(status().isConflict());
    }

    @Test
    void cancellationNeedsReason_andOnlyAgentsChangeStatus() throws Exception {
        long id = receiveClaimApproved(501);
        String url = "/api/compensations/" + id + "/status";

        mvc.perform(as(patch(url), OWNER, "CLIENT").contentType(MediaType.APPLICATION_JSON).content(statusBody("APPROVED", null)))
                .andExpect(status().isForbidden());
        mvc.perform(as(patch(url), "admin-1", "ADMIN").contentType(MediaType.APPLICATION_JSON).content(statusBody("APPROVED", null)))
                .andExpect(status().isForbidden());
        mvc.perform(as(patch(url), "agent-1", "AGENT").contentType(MediaType.APPLICATION_JSON).content(statusBody("CANCELLED", " ")))
                .andExpect(status().isBadRequest());
        mvc.perform(as(patch(url), "agent-1", "AGENT").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.status").exists());
        mvc.perform(as(patch(url), "agent-1", "AGENT").contentType(MediaType.APPLICATION_JSON).content(statusBody("REFUNDED", null)))
                .andExpect(status().isBadRequest());
        mvc.perform(as(patch(url), "agent-1", "AGENT").contentType(MediaType.APPLICATION_JSON)
                        .content(statusBody("CANCELLED", "Fraude averee")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.statusReason").value("Fraude averee"));
    }

    // ------------------------------------------------------------------ recalcul et audit

    @Test
    void recalculateRereadsGuarantees_andKeepsEveryCalculation() throws Exception {
        long id = receiveClaimApproved(501);
        when(contractClient.getContract(102L)).thenReturn(new ContractView(102L, OWNER, "ACTIVE", List.of(
                new GuaranteeView(1L, "Dommages collision", new BigDecimal("1000.00"), new BigDecimal("300.00")))));

        mvc.perform(as(post("/api/compensations/" + id + "/recalculate"), "agent-1", "AGENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approvedAmount").value(1000.00))
                .andExpect(jsonPath("$.deductible").value(300.00))
                .andExpect(jsonPath("$.coverageLimit").value(1000.00));

        mvc.perform(as(get("/api/compensations/" + id + "/calculations"), "agent-1", "AGENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].result").value(1600.00))
                .andExpect(jsonPath("$[1].result").value(1000.00))
                .andExpect(jsonPath("$[1].eligibleAmount").value(1500.00))
                .andExpect(jsonPath("$[1].ceilingApplied").value(1000.00));
        mvc.perform(as(get("/api/compensations/" + id + "/calculations"), OWNER, "CLIENT"))
                .andExpect(status().isForbidden());
    }

    @Test
    void recalculateIsRefusedOnceApproved_orForClients() throws Exception {
        long id = receiveClaimApproved(501);

        mvc.perform(as(post("/api/compensations/" + id + "/recalculate"), OWNER, "CLIENT"))
                .andExpect(status().isForbidden());
        mvc.perform(as(patch("/api/compensations/" + id + "/status"), "agent-1", "AGENT")
                        .contentType(MediaType.APPLICATION_JSON).content(statusBody("APPROVED", null)))
                .andExpect(status().isOk());
        mvc.perform(as(post("/api/compensations/" + id + "/recalculate"), "agent-1", "AGENT"))
                .andExpect(status().isConflict());
    }

    @Test
    void recalculateWhileContractServiceDown_returns503() throws Exception {
        long id = receiveClaimApproved(501);
        when(contractClient.getContract(102L)).thenThrow(new RuntimeException("Read timed out"));

        mvc.perform(as(post("/api/compensations/" + id + "/recalculate"), "agent-1", "AGENT"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.title").value("Service unavailable"));
        mvc.perform(as(get("/api/compensations/" + id + "/calculations"), "agent-1", "AGENT"))
                .andExpect(jsonPath("$.length()").value(1));
    }

    // ------------------------------------------------------------------ divers

    @Test
    void missingIdentityHeader_returns400() throws Exception {
        mvc.perform(get("/api/compensations/1").header("X-User-Role", "AGENT"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Missing header"));
    }

    @Test
    void helloAndSwaggerAreExposed() throws Exception {
        mvc.perform(get("/api/compensations/hello"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.startsWith("Hello I'm Compensation Service")));
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Compensation Microservice API"))
                .andExpect(jsonPath("$.paths['/api/compensations/{id}/status']").exists())
                .andExpect(jsonPath("$.paths['/api/compensations/{id}/recalculate']").exists());
    }
}
