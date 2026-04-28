package com.experiment.requestapproval.workflow;

import com.experiment.requestapproval.domain.RequestStatus;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

@Component
public class RequestStateMachine {

    private static final Map<RequestStatus, Map<String, RequestStatus>> TRANSITIONS = new EnumMap<>(RequestStatus.class);

    static {
        TRANSITIONS.put(RequestStatus.DRAFT, Map.of("submit", RequestStatus.SUBMITTED));
        TRANSITIONS.put(RequestStatus.SUBMITTED, Map.of("startApproval", RequestStatus.IN_APPROVAL));
        TRANSITIONS.put(RequestStatus.IN_APPROVAL, Map.of(
                "approve", RequestStatus.APPROVED,
                "reject", RequestStatus.REJECTED,
                "requestRevision", RequestStatus.REVISION_REQUIRED
        ));
        TRANSITIONS.put(RequestStatus.REVISION_REQUIRED, Map.of("resubmit", RequestStatus.SUBMITTED));
        TRANSITIONS.put(RequestStatus.APPROVED, Map.of("close", RequestStatus.CLOSED));
        TRANSITIONS.put(RequestStatus.REJECTED, Map.of("close", RequestStatus.CLOSED));
    }

    public RequestStatus nextStatus(RequestStatus from, String action) {
        Map<String, RequestStatus> fromMap = TRANSITIONS.get(from);
        if (fromMap == null || !fromMap.containsKey(action)) {
            throw new IllegalTransitionException("No transition '" + action + "' from " + from);
        }
        return fromMap.get(action);
    }

    public boolean allowsTransition(RequestStatus from, String action) {
        Map<String, RequestStatus> fromMap = TRANSITIONS.get(from);
        return fromMap != null && fromMap.containsKey(action);
    }

    public Set<String> actionsFrom(RequestStatus status) {
        Map<String, RequestStatus> m = TRANSITIONS.get(status);
        return m == null ? Set.of() : m.keySet();
    }
}
