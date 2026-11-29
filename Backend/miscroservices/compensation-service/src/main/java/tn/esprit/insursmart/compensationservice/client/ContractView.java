package tn.esprit.insursmart.compensationservice.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/**
 * Vue minimale d'un contrat lue chez contract-service (ContractResponse).
 * Seuls les champs utiles au calcul sont lus ; les autres sont ignores, donc une evolution
 * de ContractResponse ne casse pas compensation-service.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ContractView(Long id, String userId, String status, List<GuaranteeView> guarantees) {

    public List<GuaranteeView> guaranteesOrEmpty() {
        return guarantees == null ? List.of() : guarantees;
    }
}
