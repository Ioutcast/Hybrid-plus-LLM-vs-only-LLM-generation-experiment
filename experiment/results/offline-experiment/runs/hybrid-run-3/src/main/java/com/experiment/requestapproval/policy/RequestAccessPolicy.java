package com.experiment.requestapproval.policy;

import com.experiment.requestapproval.domain.Request;
import com.experiment.requestapproval.domain.RequestStatus;
import com.experiment.requestapproval.domain.Role;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.UUID;

@Component
public class RequestAccessPolicy {

    public void assertCanMutateStatus(Set<Role> roles) {
        boolean canMutate = roles.contains(Role.AUTHOR)
                || roles.contains(Role.APPROVER)
                || roles.contains(Role.ADMIN);
        if (!canMutate) {
            throw new PolicyViolationException("VIEWER cannot change request status");
        }
    }

    public void assertSubmit(UUID actorId, Request request, Set<Role> roles) {
        if (!roles.contains(Role.AUTHOR) && !roles.contains(Role.ADMIN)) {
            throw new PolicyViolationException("Only AUTHOR or ADMIN can submit");
        }
        if (!actorId.equals(request.getAuthorId()) && !roles.contains(Role.ADMIN)) {
            throw new PolicyViolationException("Only author can submit this request");
        }
    }

    public void assertStartApproval(Set<Role> roles) {
        if (!roles.contains(Role.APPROVER) && !roles.contains(Role.ADMIN)) {
            throw new PolicyViolationException("Only APPROVER or ADMIN can start approval");
        }
    }

    public void assertResubmit(UUID actorId, Request request, Set<Role> roles) {
        if (request.getStatus() != RequestStatus.REVISION_REQUIRED) {
            throw new PolicyViolationException("Resubmit only allowed from REVISION_REQUIRED");
        }
        assertSubmit(actorId, request, roles);
    }

    public void assertClose(Set<Role> roles) {
        if (!roles.contains(Role.ADMIN)) {
            throw new PolicyViolationException("Only ADMIN can close");
        }
    }

    public void assertApproveOrRejectOrRevision(UUID actorId, Request request, Set<Role> roles) {
        if (!roles.contains(Role.APPROVER) && !roles.contains(Role.ADMIN)) {
            throw new PolicyViolationException("Only APPROVER or ADMIN can perform this action");
        }
        if (request.getStatus() != RequestStatus.IN_APPROVAL) {
            throw new PolicyViolationException("Request must be IN_APPROVAL");
        }
    }
}
