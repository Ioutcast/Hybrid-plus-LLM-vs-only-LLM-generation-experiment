package com.experiment.requestapproval.repository;

import com.experiment.requestapproval.domain.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AuditLogRepository extends JpaRepository<AuditLog, String> {

    List<AuditLog> findByRequestIdOrderByCreatedAtAsc(String requestId);

    long countByRequestId(String requestId);

    default List<AuditLog> findByRequestIdOrderByCreatedAtAsc(UUID requestId) {
        return findByRequestIdOrderByCreatedAtAsc(requestId.toString());
    }

    default long countByRequestId(UUID requestId) {
        return countByRequestId(requestId.toString());
    }
}
