package com.experiment.requestapproval;

import com.experiment.requestapproval.domain.RequestStatus;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 4 audit tests — each status change must log AuditLog. */
class RequestAuditTest extends BaseIntegrationTest {

    @Test
    void a01_submitWritesAudit() throws Exception {
        String id = createDraft();
        mockMvc.perform(post("/api/requests/" + id + "/submit")
                .header("X-User-Id", hdrUser(authorId))
                .header("X-User-Roles", hdrRoles("AUTHOR")));
        assertThat(auditLogRepository.findByRequestIdOrderByCreatedAtAsc(UUID.fromString(id))).hasSize(1);
    }

    @Test
    void a02_approveWritesOldAndNewStatus() throws Exception {
        String id = toInApproval();
        mockMvc.perform(post("/api/requests/" + id + "/approve")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"comment\":\"ok\"}")
                .header("X-User-Id", hdrUser(approverId))
                .header("X-User-Roles", hdrRoles("APPROVER")));
        var logs = auditLogRepository.findByRequestIdOrderByCreatedAtAsc(UUID.fromString(id));
        var last = logs.get(logs.size() - 1);
        assertThat(last.getOldStatus()).isEqualTo(RequestStatus.IN_APPROVAL);
        assertThat(last.getNewStatus()).isEqualTo(RequestStatus.APPROVED);
        assertThat(last.getAction()).isEqualTo("approve");
    }

    @Test
    void a03_eachTransitionAddsRow() throws Exception {
        String id = createDraft();
        submit(id);
        start(id);
        long n1 = auditLogRepository.countByRequestId(UUID.fromString(id));
        mockMvc.perform(post("/api/requests/" + id + "/approve")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"comment\":\"x\"}")
                .header("X-User-Id", hdrUser(approverId))
                .header("X-User-Roles", hdrRoles("APPROVER")));
        long n2 = auditLogRepository.countByRequestId(UUID.fromString(id));
        assertThat(n2).isEqualTo(n1 + 1);
    }

    @Test
    void a04_rejectWritesAuditWithComment() throws Exception {
        String id = toInApproval();
        mockMvc.perform(post("/api/requests/" + id + "/reject")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"comment\":\"nope\"}")
                .header("X-User-Id", hdrUser(approverId))
                .header("X-User-Roles", hdrRoles("APPROVER")));
        var logs = auditLogRepository.findByRequestIdOrderByCreatedAtAsc(UUID.fromString(id));
        assertThat(logs.get(logs.size() - 1).getComment()).isEqualTo("nope");
    }

    private String createDraft() throws Exception {
        String body = mockMvc.perform(post("/api/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"t\",\"description\":\"d\"}")
                        .header("X-User-Id", hdrUser(authorId))
                        .header("X-User-Roles", hdrRoles("AUTHOR")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asText();
    }

    private void submit(String id) throws Exception {
        mockMvc.perform(post("/api/requests/" + id + "/submit")
                .header("X-User-Id", hdrUser(authorId))
                .header("X-User-Roles", hdrRoles("AUTHOR")));
    }

    private void start(String id) throws Exception {
        mockMvc.perform(post("/api/requests/" + id + "/start-approval")
                .header("X-User-Id", hdrUser(approverId))
                .header("X-User-Roles", hdrRoles("APPROVER")));
    }

    private String toInApproval() throws Exception {
        String id = createDraft();
        submit(id);
        start(id);
        return id;
    }
}
