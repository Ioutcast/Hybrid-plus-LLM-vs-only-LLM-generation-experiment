package com.experiment.requestapproval.domain;

import javax.persistence.Access;
import javax.persistence.AccessType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.Id;
import javax.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audit_logs")
@Access(AccessType.FIELD)
public class AuditLog {

    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, name = "request_id", length = 36)
    private String requestId;

    @Column(nullable = false, name = "actor_id", length = 36)
    private String actorId;

    @Column(nullable = false)
    private String action;

    @Enumerated(EnumType.STRING)
    @Column(name = "old_status")
    private RequestStatus oldStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status")
    private RequestStatus newStatus;

    @Column(columnDefinition = "TEXT")
    private String comment;

    @Column(nullable = false)
    private Instant createdAt;

    protected AuditLog() {
    }

    public AuditLog(UUID id, UUID requestId, UUID actorId, String action,
                    RequestStatus oldStatus, RequestStatus newStatus, String comment, Instant createdAt) {
        this.id = id.toString();
        this.requestId = requestId.toString();
        this.actorId = actorId.toString();
        this.action = action;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.comment = comment;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return UUID.fromString(id);
    }

    public UUID getRequestId() {
        return UUID.fromString(requestId);
    }

    public UUID getActorId() {
        return UUID.fromString(actorId);
    }

    public String getAction() {
        return action;
    }

    public RequestStatus getOldStatus() {
        return oldStatus;
    }

    public RequestStatus getNewStatus() {
        return newStatus;
    }

    public String getComment() {
        return comment;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
