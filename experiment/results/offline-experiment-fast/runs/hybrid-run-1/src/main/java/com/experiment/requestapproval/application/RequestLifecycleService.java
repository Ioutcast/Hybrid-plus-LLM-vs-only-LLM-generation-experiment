package com.experiment.requestapproval.application;

import com.experiment.requestapproval.audit.AuditService;
import com.experiment.requestapproval.domain.Request;
import com.experiment.requestapproval.domain.RequestStatus;
import com.experiment.requestapproval.domain.Role;
import com.experiment.requestapproval.policy.ApprovalPolicy;
import com.experiment.requestapproval.policy.PolicyViolationException;
import com.experiment.requestapproval.policy.RequestAccessPolicy;
import com.experiment.requestapproval.repository.RequestRepository;
import com.experiment.requestapproval.workflow.IllegalTransitionException;
import com.experiment.requestapproval.workflow.TransitionValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;

@Service
public class RequestLifecycleService {

    private final RequestRepository requestRepository;
    private final TransitionValidator transitionValidator;
    private final RequestAccessPolicy accessPolicy;
    private final ApprovalPolicy approvalPolicy;
    private final AuditService auditService;

    public RequestLifecycleService(RequestRepository requestRepository,
                                   TransitionValidator transitionValidator,
                                   RequestAccessPolicy accessPolicy,
                                   ApprovalPolicy approvalPolicy,
                                   AuditService auditService) {
        this.requestRepository = requestRepository;
        this.transitionValidator = transitionValidator;
        this.accessPolicy = accessPolicy;
        this.approvalPolicy = approvalPolicy;
        this.auditService = auditService;
    }

    @Transactional
    public Request applyTransition(UUID requestId, UUID actorId, Set<Role> roles, String action, String comment) {
        Request request = requestRepository.findById(requestId.toString())
                .orElseThrow(() -> new NotFoundException("Request not found"));

        accessPolicy.assertCanMutateStatus(roles);

        if (request.getStatus() == RequestStatus.CLOSED) {
            throw new PolicyViolationException("CLOSED request cannot be changed");
        }

        if ("submit".equals(action)) {
            accessPolicy.assertSubmit(actorId, request, roles);
        } else if ("startApproval".equals(action)) {
            accessPolicy.assertStartApproval(roles);
        } else if ("resubmit".equals(action)) {
            accessPolicy.assertResubmit(actorId, request, roles);
        } else if ("close".equals(action)) {
            accessPolicy.assertClose(roles);
        } else if ("approve".equals(action) || "reject".equals(action) || "requestRevision".equals(action)) {
            transitionValidator.validate(request, action);
            accessPolicy.assertApproveOrRejectOrRevision(actorId, request, roles);
            approvalPolicy.assertApproverNotAuthor(actorId, request, roles, action);
            approvalPolicy.assertCommentWhenRequired(action, comment);
        }

        RequestStatus oldStatus = request.getStatus();
        RequestStatus newStatus;
        try {
            newStatus = transitionValidator.resolveNext(request, action);
        } catch (IllegalTransitionException e) {
            throw e;
        }
        request.setStatus(newStatus);
        requestRepository.save(request);
        auditService.recordStatusChange(requestId, actorId, action, oldStatus, newStatus, comment);
        return request;
    }
}
