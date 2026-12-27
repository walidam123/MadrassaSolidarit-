package com.madrassa.analytics.repository;

import com.madrassa.analytics.entity.StatusAuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface StatusAuditLogRepository extends JpaRepository<StatusAuditLog, UUID> {

    Page<StatusAuditLog> findByEntityTypeIgnoreCase(String entityType, Pageable pageable);

    Page<StatusAuditLog> findByEntityId(UUID entityId, Pageable pageable);

    Page<StatusAuditLog> findByEntityTypeIgnoreCaseAndEntityId(String entityType, UUID entityId, Pageable pageable);

    long countByEntityTypeAndNewStatus(String entityType, String newStatus);

    List<StatusAuditLog> findTop15ByOrderByChangedAtDesc();

    List<StatusAuditLog> findAllByOrderByChangedAtDesc();
}
