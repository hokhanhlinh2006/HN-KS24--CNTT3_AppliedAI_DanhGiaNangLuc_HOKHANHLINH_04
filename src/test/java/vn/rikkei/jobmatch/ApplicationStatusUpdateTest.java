package vn.rikkei.jobmatch;

import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.jobmatch.job.Job;
import vn.rikkei.jobmatch.job.JobRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ApplicationStatusUpdateTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private Long createSubmittedApplication(Job openJob, String email) throws Exception {
        String body = mvc.perform(post("/api/jobs/{id}/applications", openJob.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateEmail\": \"" + email + "\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(body).path("id").asLong();
    }

    private Job anyOpenJob() {
        List<Job> openJobs = jobRepository.findByStatusOrderByIdAsc("OPEN");
        assertFalse(openJobs.isEmpty());
        return openJobs.get(0);
    }

    @Test
    void submittedToReviewingReturns200AndKeepsJobOpen() throws Exception {
        Job openJob = anyOpenJob();
        Long appId = createSubmittedApplication(openJob, "f1.review@example.com");

        mvc.perform(patch("/api/applications/{id}/status", appId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"REVIEWING\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(appId))
                .andExpect(jsonPath("$.jobId").value(openJob.getId()))
                .andExpect(jsonPath("$.jobTitle").value(openJob.getTitle()))
                .andExpect(jsonPath("$.candidateEmail").value("f1.review@example.com"))
                .andExpect(jsonPath("$.status").value("REVIEWING"))
                .andExpect(jsonPath("$.appliedAt").isNotEmpty());

        assertEquals("OPEN", jobRepository.findById(openJob.getId()).orElseThrow().getStatus());
    }

    @Test
    void submittedToRejectedReturns200AndKeepsJobOpen() throws Exception {
        Job openJob = anyOpenJob();
        Long appId = createSubmittedApplication(openJob, "f1.sub.rej@example.com");

        mvc.perform(patch("/api/applications/{id}/status", appId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"REJECTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(appId))
                .andExpect(jsonPath("$.status").value("REJECTED"));

        assertEquals("OPEN", jobRepository.findById(openJob.getId()).orElseThrow().getStatus());
    }

    @Test
    void reviewingToRejectedReturns200AndKeepsJobOpen() throws Exception {
        Job openJob = anyOpenJob();
        Long appId = createSubmittedApplication(openJob, "f1.rev.rej@example.com");

        mvc.perform(patch("/api/applications/{id}/status", appId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"REVIEWING\"}"))
                .andExpect(status().isOk());

        mvc.perform(patch("/api/applications/{id}/status", appId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"REJECTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(appId))
                .andExpect(jsonPath("$.status").value("REJECTED"));

        assertEquals("OPEN", jobRepository.findById(openJob.getId()).orElseThrow().getStatus());
    }

    @Test
    void reviewingToHiredReturns200AndClosesJob() throws Exception {
        Job openJob = anyOpenJob();
        Long appId = createSubmittedApplication(openJob, "f1.hired@example.com");

        mvc.perform(patch("/api/applications/{id}/status", appId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"REVIEWING\"}"))
                .andExpect(status().isOk());

        mvc.perform(patch("/api/applications/{id}/status", appId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"HIRED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(appId))
                .andExpect(jsonPath("$.jobId").value(openJob.getId()))
                .andExpect(jsonPath("$.status").value("HIRED"));

        mvc.perform(get("/api/jobs/{id}", openJob.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));

        mvc.perform(post("/api/jobs/{id}/applications", openJob.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateEmail\": \"f1.after.hire@example.com\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("JOB_CLOSED"));
    }

    @Test
    void invalidTransitionsReturn409InvalidTransition() throws Exception {
        Job openJob = anyOpenJob();
        Long appId1 = createSubmittedApplication(openJob, "f1.inv1@example.com");

        // SUBMITTED -> HIRED (không hợp lệ)
        mvc.perform(patch("/api/applications/{id}/status", appId1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"HIRED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("INVALID_TRANSITION"));

        // SUBMITTED -> SUBMITTED (không hợp lệ)
        mvc.perform(patch("/api/applications/{id}/status", appId1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"SUBMITTED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("INVALID_TRANSITION"));

        // REJECTED -> REVIEWING (không hợp lệ)
        mvc.perform(patch("/api/applications/{id}/status", appId1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"REJECTED\"}"))
                .andExpect(status().isOk());
        mvc.perform(patch("/api/applications/{id}/status", appId1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"REVIEWING\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("INVALID_TRANSITION"));

        // HIRED -> REJECTED (không hợp lệ)
        Long appId2 = createSubmittedApplication(openJob, "f1.inv2@example.com");
        mvc.perform(patch("/api/applications/{id}/status", appId2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"REVIEWING\"}"))
                .andExpect(status().isOk());
        mvc.perform(patch("/api/applications/{id}/status", appId2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"HIRED\"}"))
                .andExpect(status().isOk());
        mvc.perform(patch("/api/applications/{id}/status", appId2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"REJECTED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("INVALID_TRANSITION"));
    }

    @Test
    void invalidStatusValuesReturn400ValidationFailed() throws Exception {
        Job openJob = anyOpenJob();
        Long appId = createSubmittedApplication(openJob, "f1.val@example.com");

        for (String payload : List.of(
                "{\"status\": \"UNKNOWN\"}",
                "{\"status\": \"reviewing\"}",
                "{\"status\": \"\"}",
                "{}")) {
            mvc.perform(patch("/api/applications/{id}/status", appId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.details", hasSize(greaterThan(0))));
        }
    }

    @Test
    void nonExistentApplicationReturns404NotFound() throws Exception {
        mvc.perform(patch("/api/applications/{id}/status", 999999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"REVIEWING\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }
}
