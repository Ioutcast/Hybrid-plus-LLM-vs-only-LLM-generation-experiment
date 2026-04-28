package com.experiment.requestapproval.policy;

import com.experiment.requestapproval.domain.Request;
import com.experiment.requestapproval.domain.Role;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.UUID;

@Component
public class ApprovalPolicy {

    public void assertApproverNotAuthor(UUID actorId, Request request, Set<Role> roles, String action) {
        if ("approve".equals(action) && actorId.equals(request.getAuthorId())) {
            throw new PolicyViolationException("Author cannot approve own request");
        }
        if (("approve".equals(action) || "reject".equals(action) || "requestRevision".equals(action))
                && actorId.equals(request.getAuthorId())) {
            throw new PolicyViolationException("Author cannot approve/reject/revision own request");
        }
    }

    public void assertCommentWhenRequired(String action, String comment) {
        if (("reject".equals(action) || "requestRevision".equals(action))
                && (comment == null || comment.isBlank())) {
            throw new PolicyViolationException("Comment is required for " + action);
        }
    }
}
