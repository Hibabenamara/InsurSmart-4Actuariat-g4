package tn.esprit.insursmart.compensationservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.insursmart.compensationservice.entity.Compensation;
import tn.esprit.insursmart.compensationservice.entity.CompensationStatus;

import java.util.List;
import java.util.Optional;

public interface CompensationRepository extends JpaRepository<Compensation, Long> {

    Optional<Compensation> findByClaimId(Long claimId);

    boolean existsByClaimId(Long claimId);

    List<Compensation> findByUserIdOrderByCalculatedAtDesc(String userId);

    List<Compensation> findByStatusOrderByCalculatedAtDesc(CompensationStatus status);

    List<Compensation> findAllByOrderByCalculatedAtDesc();
}
