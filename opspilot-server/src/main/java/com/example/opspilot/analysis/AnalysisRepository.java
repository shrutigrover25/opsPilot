package com.example.opspilot.analysis;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AnalysisRepository extends JpaRepository<Analysis, Long> {

    Optional<Analysis> findFirstByIncidentIdOrderByCreatedAtDesc(Long incidentId);

    List<Analysis> findByIncidentIdOrderByCreatedAtDesc(Long incidentId);
}
