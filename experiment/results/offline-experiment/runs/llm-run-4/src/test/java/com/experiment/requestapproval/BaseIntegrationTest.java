package com.experiment.requestapproval;

import com.experiment.requestapproval.repository.AuditLogRepository;
import com.experiment.requestapproval.repository.RequestRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestDataCleaner.class)
public abstract class BaseIntegrationTest {

    @Autowired
    private TestDataCleaner testDataCleaner;

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected AuditLogRepository auditLogRepository;

    @Autowired
    protected RequestRepository requestRepository;

    @BeforeEach
    void cleanAudit() {
        testDataCleaner.cleanAll();
    }

    protected static final UUID authorId = UUID.fromString("10000000-0000-0000-0000-000000000001");
    protected static final UUID approverId = UUID.fromString("20000000-0000-0000-0000-000000000002");
    protected static final UUID adminId = UUID.fromString("30000000-0000-0000-0000-000000000003");
    protected static final UUID viewerId = UUID.fromString("40000000-0000-0000-0000-000000000004");

    protected String hdrUser(UUID id) {
        return id.toString();
    }

    protected String hdrRoles(String... roles) {
        return String.join(",", roles);
    }
}
