package com.experiment.requestapproval.controller;

import com.experiment.requestapproval.application.ApproveRequestUseCase;
import com.experiment.requestapproval.application.RejectRequestUseCase;
import com.experiment.requestapproval.application.RequestRevisionUseCase;
import com.experiment.requestapproval.dto.ApprovalDecisionDto;
import com.experiment.requestapproval.dto.RequestResponseDto;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/requests")
public class ApprovalController {

    private final ApproveRequestUseCase approveRequestUseCase;
    private final RejectRequestUseCase rejectRequestUseCase;
    private final RequestRevisionUseCase requestRevisionUseCase;

    public ApprovalController(
            ApproveRequestUseCase approveRequestUseCase,
            RejectRequestUseCase rejectRequestUseCase,
            RequestRevisionUseCase requestRevisionUseCase) {
        this.approveRequestUseCase = approveRequestUseCase;
        this.rejectRequestUseCase = rejectRequestUseCase;
        this.requestRevisionUseCase = requestRevisionUseCase;
    }

    @PostMapping("/{id}/approve")
    public RequestResponseDto approve(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String rolesHeader,
            @RequestBody(required = false) ApprovalDecisionDto body) {
        UserContext ctx = UserContext.fromHeaders(userId, rolesHeader);
        String comment = body == null ? null : body.getComment();
        return RequestResponseDto.from(
                approveRequestUseCase.execute(id, ctx.getUserId(), ctx.getRoles(), comment));
    }

    @PostMapping("/{id}/reject")
    public RequestResponseDto reject(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String rolesHeader,
            @RequestBody ApprovalDecisionDto body) {
        UserContext ctx = UserContext.fromHeaders(userId, rolesHeader);
        String comment = body == null ? null : body.getComment();
        return RequestResponseDto.from(
                rejectRequestUseCase.execute(id, ctx.getUserId(), ctx.getRoles(), comment));
    }

    @PostMapping("/{id}/request-revision")
    public RequestResponseDto requestRevision(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String rolesHeader,
            @RequestBody ApprovalDecisionDto body) {
        UserContext ctx = UserContext.fromHeaders(userId, rolesHeader);
        String comment = body == null ? null : body.getComment();
        return RequestResponseDto.from(
                requestRevisionUseCase.execute(id, ctx.getUserId(), ctx.getRoles(), comment));
    }
}
