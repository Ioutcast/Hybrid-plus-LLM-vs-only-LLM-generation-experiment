package com.experiment.requestapproval.audit;

import com.experiment.requestapproval.domain.AuditLog;
import com.experiment.requestapproval.domain.RequestStatus;
import com.experiment.requestapproval.repository.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void recordStatusChange(UUID requestId, UUID actorId, String action,
                                   RequestStatus oldStatus, RequestStatus newStatus, String comment) {
        AuditLog log = new AuditLog(
                UUID.randomUUID(),
                requestId,
                actorId,
                action,
                oldStatus,
                newStatus,
                comment,
                Instant.now()
        );
        auditLogRepository.save(log);
    }
}
