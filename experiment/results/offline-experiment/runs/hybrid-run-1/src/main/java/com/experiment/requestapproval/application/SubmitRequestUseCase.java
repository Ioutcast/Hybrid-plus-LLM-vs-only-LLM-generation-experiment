package com.experiment.requestapproval.application;

import com.experiment.requestapproval.domain.Request;
import com.experiment.requestapproval.domain.Role;
import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.UUID;

@Service
public class SubmitRequestUseCase {

    private final RequestLifecycleService lifecycleService;

    public SubmitRequestUseCase(RequestLifecycleService lifecycleService) {
        this.lifecycleService = lifecycleService;
    }

    public Request execute(UUID requestId, UUID actorId, Set<Role> roles) {
        return lifecycleService.applyTransition(requestId, actorId, roles, "submit", null);
    }
}
