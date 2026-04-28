package com.experiment.requestapproval.controller;

import com.experiment.requestapproval.application.CreateRequestUseCase;
import com.experiment.requestapproval.application.GetRequestUseCase;
import com.experiment.requestapproval.application.StartApprovalUseCase;
import com.experiment.requestapproval.application.SubmitRequestUseCase;
import com.experiment.requestapproval.application.ResubmitRequestUseCase;
import com.experiment.requestapproval.application.CloseRequestUseCase;
import com.experiment.requestapproval.domain.Role;
import com.experiment.requestapproval.dto.CreateRequestDto;
import com.experiment.requestapproval.dto.RequestResponseDto;
import javax.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/requests")
public class RequestController {

    private final CreateRequestUseCase createRequestUseCase;
    private final GetRequestUseCase getRequestUseCase;
    private final SubmitRequestUseCase submitRequestUseCase;
    private final StartApprovalUseCase startApprovalUseCase;
    private final ResubmitRequestUseCase resubmitRequestUseCase;
    private final CloseRequestUseCase closeRequestUseCase;

    public RequestController(
            CreateRequestUseCase createRequestUseCase,
            GetRequestUseCase getRequestUseCase,
            SubmitRequestUseCase submitRequestUseCase,
            StartApprovalUseCase startApprovalUseCase,
            ResubmitRequestUseCase resubmitRequestUseCase,
            CloseRequestUseCase closeRequestUseCase) {
        this.createRequestUseCase = createRequestUseCase;
        this.getRequestUseCase = getRequestUseCase;
        this.submitRequestUseCase = submitRequestUseCase;
        this.startApprovalUseCase = startApprovalUseCase;
        this.resubmitRequestUseCase = resubmitRequestUseCase;
        this.closeRequestUseCase = closeRequestUseCase;
    }

    @PostMapping
    public ResponseEntity<RequestResponseDto> create(
            @Valid @RequestBody CreateRequestDto dto,
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String rolesHeader) {
        UserContext ctx = UserContext.fromHeaders(userId, rolesHeader);
        assertAuthorOrAdmin(ctx.getRoles());
        var created = createRequestUseCase.execute(dto.getTitle(), dto.getDescription(), ctx.getUserId());
        return ResponseEntity.status(HttpStatus.CREATED).body(RequestResponseDto.from(created));
    }

    @GetMapping("/{id}")
    public RequestResponseDto get(@PathVariable UUID id) {
        return RequestResponseDto.from(getRequestUseCase.execute(id));
    }

    @PostMapping("/{id}/submit")
    public RequestResponseDto submit(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String rolesHeader) {
        UserContext ctx = UserContext.fromHeaders(userId, rolesHeader);
        return RequestResponseDto.from(submitRequestUseCase.execute(id, ctx.getUserId(), ctx.getRoles()));
    }

    @PostMapping("/{id}/start-approval")
    public RequestResponseDto startApproval(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String rolesHeader) {
        UserContext ctx = UserContext.fromHeaders(userId, rolesHeader);
        return RequestResponseDto.from(startApprovalUseCase.execute(id, ctx.getUserId(), ctx.getRoles()));
    }

    @PostMapping("/{id}/resubmit")
    public RequestResponseDto resubmit(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String rolesHeader) {
        UserContext ctx = UserContext.fromHeaders(userId, rolesHeader);
        return RequestResponseDto.from(resubmitRequestUseCase.execute(id, ctx.getUserId(), ctx.getRoles()));
    }

    @PostMapping("/{id}/close")
    public RequestResponseDto close(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String rolesHeader) {
        UserContext ctx = UserContext.fromHeaders(userId, rolesHeader);
        return RequestResponseDto.from(closeRequestUseCase.execute(id, ctx.getUserId(), ctx.getRoles()));
    }

    private void assertAuthorOrAdmin(Set<Role> roles) {
        if (!roles.contains(Role.AUTHOR) && !roles.contains(Role.ADMIN)) {
            throw new com.experiment.requestapproval.policy.PolicyViolationException(
                    "Only AUTHOR or ADMIN can create requests");
        }
    }
}
