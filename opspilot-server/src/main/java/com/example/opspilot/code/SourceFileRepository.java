package com.example.opspilot.code;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SourceFileRepository extends JpaRepository<SourceFile, Long> {

    Optional<SourceFile> findByServiceAndClassName(String service, String className);

    long countByService(String service);

    @Modifying
    @Query("delete from SourceFile s where s.service = :service")
    int deleteByService(@Param("service") String service);
}
