package com.experiment.requestapproval.workflow;

import com.experiment.requestapproval.domain.Request;
import com.experiment.requestapproval.domain.RequestStatus;
import org.springframework.stereotype.Component;

@Component
public class TransitionValidator {

    private final RequestStateMachine stateMachine;

    public TransitionValidator(RequestStateMachine stateMachine) {
        this.stateMachine = stateMachine;
    }

    public void validate(Request request, String action) {
        RequestStatus from = request.getStatus();
        if (from == RequestStatus.CLOSED) {
            throw new IllegalTransitionException("Request is CLOSED and cannot be changed");
        }
        if (!stateMachine.allowsTransition(from, action)) {
            throw new IllegalTransitionException(
                    "Transition '" + action + "' not allowed from " + from);
        }
        // BR: cannot go DRAFT -> APPROVED directly (only via submit + ... + approve)
        if (from == RequestStatus.DRAFT && "approve".equals(action)) {
            throw new IllegalTransitionException("Cannot approve from DRAFT");
        }
    }

    public RequestStatus resolveNext(Request request, String action) {
        validate(request, action);
        return stateMachine.nextStatus(request.getStatus(), action);
    }
}
