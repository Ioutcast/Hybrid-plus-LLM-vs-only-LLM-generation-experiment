package com.experiment.requestapproval.domain;

import java.util.UUID;

public class ApprovalDecision {

    private final UUID requestId;
    private final UUID approverId;
    private final String action;
    private final String comment;

    public ApprovalDecision(UUID requestId, UUID approverId, String action, String comment) {
        this.requestId = requestId;
        this.approverId = approverId;
        this.action = action;
        this.comment = comment;
    }

    public UUID getRequestId() {
        return requestId;
    }

    public UUID getApproverId() {
        return approverId;
    }

    public String getAction() {
        return action;
    }

    public String getComment() {
        return comment;
    }
}
