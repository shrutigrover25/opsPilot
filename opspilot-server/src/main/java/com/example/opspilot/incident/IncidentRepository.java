package com.example.opspilot.incident;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface IncidentRepository extends JpaRepository<Incident, Long> {

    Optional<Incident> findByFingerprint(String fingerprint);

    /**
     * Creates the incident unless another request (or another instance) already did.
     * Returns 1 when this call created it.
     */
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into incident (fingerprint, service, exception_type, message_pattern, culprit, status,
                                  analysis_status, occurrence_count, first_seen, last_seen)
            values (:fingerprint, :service, :exceptionType, :messagePattern, :culprit, 'OPEN',
                    'PENDING', 0, :seenAt, :seenAt)
            on conflict (fingerprint) do nothing
            """)
    int insertIfAbsent(@Param("fingerprint") String fingerprint, @Param("service") String service,
                       @Param("exceptionType") String exceptionType, @Param("messagePattern") String messagePattern,
                       @Param("culprit") String culprit, @Param("seenAt") Instant seenAt);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Incident i where i.id = :id")
    Optional<Incident> lockById(@Param("id") Long id);

    @Modifying
    @Query("update Incident i set i.analysisStatus = :status where i.id = :id")
    int updateAnalysisStatus(@Param("id") Long id, @Param("status") AnalysisStatus status);

    @Modifying
    @Query("update Incident i set i.lastAlertedAt = :at where i.id = :id")
    int markAlerted(@Param("id") Long id, @Param("at") Instant at);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Incident i where i.fingerprint = :fingerprint")
    Optional<Incident> lockByFingerprint(@Param("fingerprint") String fingerprint);

    @Query("""
            select i from Incident i
            where (:service is null or i.service = :service)
              and (:status is null or i.status = :status)
            order by i.lastSeen desc
            """)
    Page<Incident> search(@Param("service") String service, @Param("status") IncidentStatus status, Pageable pageable);
}
