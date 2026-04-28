package com.experiment.requestapproval;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 10 workflow / transition tests.
 */
class RequestWorkflowTest extends BaseIntegrationTest {

    @Test
    void w01_submit_movesDraftToSubmitted() throws Exception {
        String id = createDraft();
        mockMvc.perform(post("/api/requests/" + id + "/submit")
                        .header("X-User-Id", hdrUser(authorId))
                        .header("X-User-Roles", hdrRoles("AUTHOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));
    }

    @Test
    void w02_submitFromNonDraftFails() throws Exception {
        String id = createDraft();
        submitAsAuthor(id);
        mockMvc.perform(post("/api/requests/" + id + "/submit")
                        .header("X-User-Id", hdrUser(authorId))
                        .header("X-User-Roles", hdrRoles("AUTHOR")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void w03_startApproval_submittedToInApproval() throws Exception {
        String id = createDraft();
        submitAsAuthor(id);
        mockMvc.perform(post("/api/requests/" + id + "/start-approval")
                        .header("X-User-Id", hdrUser(approverId))
                        .header("X-User-Roles", hdrRoles("APPROVER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_APPROVAL"));
    }

    @Test
    void w04_approve_toApproved() throws Exception {
        String id = toInApproval();
        mockMvc.perform(post("/api/requests/" + id + "/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"ok\"}")
                        .header("X-User-Id", hdrUser(approverId))
                        .header("X-User-Roles", hdrRoles("APPROVER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void w05_reject_withComment_toRejected() throws Exception {
        String id = toInApproval();
        mockMvc.perform(post("/api/requests/" + id + "/reject")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"no\"}")
                        .header("X-User-Id", hdrUser(approverId))
                        .header("X-User-Roles", hdrRoles("APPROVER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));
    }

    @Test
    void w06_requestRevision_withComment() throws Exception {
        String id = toInApproval();
        mockMvc.perform(post("/api/requests/" + id + "/request-revision")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"fix\"}")
                        .header("X-User-Id", hdrUser(approverId))
                        .header("X-User-Roles", hdrRoles("APPROVER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVISION_REQUIRED"));
    }

    @Test
    void w07_resubmit_toSubmitted() throws Exception {
        String id = toRevisionRequired();
        mockMvc.perform(post("/api/requests/" + id + "/resubmit")
                        .header("X-User-Id", hdrUser(authorId))
                        .header("X-User-Roles", hagRolesAuthor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));
    }

    @Test
    void w08_closeApproved_toClosed() throws Exception {
        String id = toApproved();
        mockMvc.perform(post("/api/requests/" + id + "/close")
                        .header("X-User-Id", hdrUser(adminId))
                        .header("X-User-Roles", hdrRoles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));
    }

    @Test
    void w09_closeRejected_toClosed() throws Exception {
        String id = toInApproval();
        mockMvc.perform(post("/api/requests/" + id + "/reject")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"x\"}")
                        .header("X-User-Id", hdrUser(approverId))
                        .header("X-User-Roles", hdrRoles("APPROVER")));
        mockMvc.perform(post("/api/requests/" + id + "/close")
                        .header("X-User-Id", hdrUser(adminId))
                        .header("X-User-Roles", hdrRoles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));
    }

    @Test
    void w10_cannotApproveFromDraft() throws Exception {
        String id = createDraft();
        mockMvc.perform(post("/api/requests/" + id + "/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .header("X-User-Id", hdrUser(approverId))
                        .header("X-User-Roles", hdrRoles("APPROVER")))
                .andExpect(status().isBadRequest());
    }

    private String hagRolesAuthor() {
        return hdrRoles("AUTHOR");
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

    private String toRevisionRequired() throws Exception {
        String id = toInApproval();
        mockMvc.perform(post("/api/requests/" + id + "/request-revision")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"comment\":\"rev\"}")
                .header("X-User-Id", hdrUser(approverId))
                .header("X-User-Roles", hdrRoles("APPROVER")));
        return id;
    }
}
