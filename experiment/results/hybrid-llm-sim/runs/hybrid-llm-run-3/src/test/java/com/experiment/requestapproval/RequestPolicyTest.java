package com.experiment.requestapproval;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 8 policy / access control tests. */
class RequestPolicyTest extends BaseIntegrationTest {

    @Test
    void p01_viewerCannotSubmit() throws Exception {
        String id = createDraft();
        mockMvc.perform(post("/api/requests/" + id + "/submit")
                        .header("X-User-Id", hdrUser(viewerId))
                        .header("X-User-Roles", hdrRoles("VIEWER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void p02_viewerCannotStartApproval() throws Exception {
        String id = createDraft();
        submitAsAuthor(id);
        mockMvc.perform(post("/api/requests/" + id + "/start-approval")
                        .header("X-User-Id", hdrUser(viewerId))
                        .header("X-User-Roles", hdrRoles("VIEWER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void p03_authorCannotApproveOwn() throws Exception {
        String id = toInApprovalSameAuthorAsApprover();
        mockMvc.perform(post("/api/requests/" + id + "/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"x\"}")
                        .header("X-User-Id", hdrUser(authorId))
                        .header("X-User-Roles", hdrRoles("AUTHOR", "APPROVER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void p04_nonApproverCannotApprove() throws Exception {
        String id = toInApproval();
        mockMvc.perform(post("/api/requests/" + id + "/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .header("X-User-Id", hdrUser(authorId))
                        .header("X-User-Roles", hdrRoles("AUTHOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void p05_onlyAdminCanClose() throws Exception {
        String id = toApproved();
        mockMvc.perform(post("/api/requests/" + id + "/close")
                        .header("X-User-Id", hdrUser(approverId))
                        .header("X-User-Roles", hdrRoles("APPROVER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void p06_cannotChangeClosed() throws Exception {
        String id = toApproved();
        mockMvc.perform(post("/api/requests/" + id + "/close")
                        .header("X-User-Id", hdrUser(adminId))
                        .header("X-User-Roles", hdrRoles("ADMIN")));

        mockMvc.perform(post("/api/requests/" + id + "/submit")
                        .header("X-User-Id", hdrUser(authorId))
                        .header("X-User-Roles", hdrRoles("AUTHOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void p07_resubmitFromSubmittedFails() throws Exception {
        String id = createDraft();
        submitAsAuthor(id);
        mockMvc.perform(post("/api/requests/" + id + "/resubmit")
                        .header("X-User-Id", hdrUser(authorId))
                        .header("X-User-Roles", hdrRoles("AUTHOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void p08_authorCannotRejectOwnRequest() throws Exception {
        String id = toInApproval();
        mockMvc.perform(post("/api/requests/" + id + "/reject")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"self\"}")
                        .header("X-User-Id", hdrUser(authorId))
                        .header("X-User-Roles", hdrRoles("AUTHOR", "APPROVER")))
                .andExpect(status().isForbidden());
    }

    /** Request where author and the only approver id in flow are same person — still use approverId for start. */
    private String toInApprovalSameAuthorAsApprover() throws Exception {
        UUID same = authorId;
        String body = mockMvc.perform(post("/api/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"t\",\"description\":\"d\"}")
                        .header("X-User-Id", hdrUser(same))
                        .header("X-User-Roles", hdrRoles("AUTHOR")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String id = objectMapper.readTree(body).get("id").asText();
        mockMvc.perform(post("/api/requests/" + id + "/submit")
                .header("X-User-Id", hdrUser(same))
                .header("X-User-Roles", hdrRoles("AUTHOR")));
        mockMvc.perform(post("/api/requests/" + id + "/start-approval")
                .header("X-User-Id", hdrUser(approverId))
                .header("X-User-Roles", hdrRoles("APPROVER")));
        return id;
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

    private void submitAsAuthor(String id) throws Exception {
        mockMvc.perform(post("/api/requests/" + id + "/submit")
                .header("X-User-Id", hdrUser(authorId))
                .header("X-User-Roles", hdrRoles("AUTHOR")));
    }

    private String toInApproval() throws Exception {
        String id = createDraft();
        submitAsAuthor(id);
        mockMvc.perform(post("/api/requests/" + id + "/start-approval")
                .header("X-User-Id", hdrUser(approverId))
                .header("X-User-Roles", hdrRoles("APPROVER")));
        return id;
    }

    private String toApproved() throws Exception {
        String id = toInApproval();
        mockMvc.perform(post("/api/requests/" + id + "/approve")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"comment\":\"ok\"}")
                .header("X-User-Id", hdrUser(approverId))
                .header("X-User-Roles", hdrRoles("APPROVER")));
        return id;
    }
}
