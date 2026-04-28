package com.experiment.requestapproval;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 4 validation / error response tests. */
class RequestValidationTest extends BaseIntegrationTest {

    @Test
    void v01_createMissingTitle_badRequest() throws Exception {
        mockMvc.perform(post("/api/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\",\"description\":\"d\"}")
                        .header("X-User-Id", hdrUser(authorId))
                        .header("X-User-Roles", hdrRoles("AUTHOR")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void v02_rejectBlankComment_badRequest() throws Exception {
        String id = toInApproval();
        mockMvc.perform(post("/api/requests/" + id + "/reject")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"   \"}")
                        .header("X-User-Id", hdrUser(approverId))
                        .header("X-User-Roles", hdrRoles("APPROVER")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void v03_revisionMissingComment_badRequest() throws Exception {
        String id = toInApproval();
        mockMvc.perform(post("/api/requests/" + id + "/request-revision")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":null}")
                        .header("X-User-Id", hdrUser(approverId))
                        .header("X-User-Roles", hdrRoles("APPROVER")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void v04_missingUserId_badRequest() throws Exception {
        mockMvc.perform(post("/api/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"t\"}")
                        .header("X-User-Roles", hdrRoles("AUTHOR")))
                .andExpect(status().isBadRequest());
    }

    private String toInApproval() throws Exception {
        String body = mockMvc.perform(post("/api/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"t\",\"description\":\"d\"}")
                        .header("X-User-Id", hdrUser(authorId))
                        .header("X-User-Roles", hdrRoles("AUTHOR")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String id = objectMapper.readTree(body).get("id").asText();
        mockMvc.perform(post("/api/requests/" + id + "/submit")
                .header("X-User-Id", hdrUser(authorId))
                .header("X-User-Roles", hdrRoles("AUTHOR")));
        mockMvc.perform(post("/api/requests/" + id + "/start-approval")
                .header("X-User-Id", hdrUser(approverId))
                .header("X-User-Roles", hdrRoles("APPROVER")));
        return id;
    }
}
