package com.experiment.requestapproval;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 4 API-level integration tests. */
class RequestControllerTest extends BaseIntegrationTest {

    @Test
    void api01_createReturns201AndBody() throws Exception {
        mockMvc.perform(post("/api/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Title\",\"description\":\"Desc\"}")
                        .header("X-User-Id", hdrUser(authorId))
                        .header("X-User-Roles", hdrRoles("AUTHOR")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.title").value("Title"));
    }

    @Test
    void api02_getById() throws Exception {
        String id = createDraft();
        mockMvc.perform(get("/api/requests/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));
    }

    @Test
    void api03_getUnknown_notFound() throws Exception {
        mockMvc.perform(get("/api/requests/" + UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }

    @Test
    void api04_e2eMinimalFlow() throws Exception {
        String id = createDraft();
        mockMvc.perform(post("/api/requests/" + id + "/submit")
                        .header("X-User-Id", hdrUser(authorId))
                        .header("X-User-Roles", hdrRoles("AUTHOR")))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/requests/" + id + "/start-approval")
                        .header("X-User-Id", hdrUser(approverId))
                        .header("X-User-Roles", hdrRoles("APPROVER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_APPROVAL"));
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
}
