package com.example.opspilot.incident;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OccurrenceRepository extends JpaRepository<Occurrence, Long> {

    long countByIncidentIdAndOccurredAtAfter(Long incidentId, Instant after);

    List<Occurrence> findByIncidentIdOrderByOccurredAtDesc(Long incidentId, Pageable pageable);

    Optional<Occurrence> findFirstByIncidentIdOrderByOccurredAtDesc(Long incidentId);
}
