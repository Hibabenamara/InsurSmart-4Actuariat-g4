package tn.esprit.insursmart.compensationservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.insursmart.compensationservice.entity.CompensationCalculation;

import java.util.List;

public interface CompensationCalculationRepository extends JpaRepository<CompensationCalculation, Long> {

    List<CompensationCalculation> findByCompensationIdOrderByComputedAtAscIdAsc(Long compensationId);
}
