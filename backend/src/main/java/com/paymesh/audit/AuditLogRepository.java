package com.paymesh.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {

    @Query("""
            SELECT a FROM AuditLog a
            WHERE (:action IS NULL OR LOWER(a.action) = LOWER(:action))
              AND (:entityType IS NULL OR LOWER(a.entityType) = LOWER(:entityType))
              AND (:search IS NULL OR LOWER(a.description) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(a.actor) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(a.entityId) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<AuditLog> search(
            @Param("action") String action,
            @Param("entityType") String entityType,
            @Param("search") String search,
            Pageable pageable
    );
}
