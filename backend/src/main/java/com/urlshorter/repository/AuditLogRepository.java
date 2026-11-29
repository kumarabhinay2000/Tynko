package com.urlshorter.repository;

import com.urlshorter.model.AuditLog;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    Page<AuditLog> findAllByActorIdOrderByCreatedAtDescIdDesc(Long actorId, Pageable pageable);

    Page<AuditLog> findAllByActorIdAndEventTypeOrderByCreatedAtDescIdDesc(
            Long actorId,
            String eventType,
            Pageable pageable);

    @Query("SELECT DISTINCT a.eventType FROM AuditLog a WHERE a.actorId = :actorId ORDER BY a.eventType ASC")
    List<String> findDistinctEventTypesByActorId(@Param("actorId") Long actorId);
}
