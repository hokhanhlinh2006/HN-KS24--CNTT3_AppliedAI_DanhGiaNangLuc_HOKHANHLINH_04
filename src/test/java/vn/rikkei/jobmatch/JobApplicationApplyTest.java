package vn.rikkei.jobmatch;

import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.jobmatch.application.ApplicationResponse;
import vn.rikkei.jobmatch.application.ApplicationService;
import vn.rikkei.jobmatch.application.ApplyRequest;
import vn.rikkei.jobmatch.job.Job;
import vn.rikkei.jobmatch.job.JobRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class JobApplicationApplyTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private ApplicationService applicationService;

    @Test
    void applyToOpenJobReturns201() throws Exception {
        List<Job> openJobs = jobRepository.findByStatusOrderByIdAsc("OPEN");
        assertFalse(openJobs.isEmpty());
        Job openJob = openJobs.get(0);

        mvc.perform(post("/api/jobs/{id}/applications", openJob.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateEmail\": \"ungvien.moi@example.com\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.jobId").value(openJob.getId()))
                .andExpect(jsonPath("$.candidateEmail").value("ungvien.moi@example.com"))
                .andExpect(jsonPath("$.status").value("SUBMITTED"));
    }

    @Test
    void applyToClosedJobReturns409JobClosed() throws Exception {
        List<Job> closedJobs = jobRepository.findByStatusOrderByIdAsc("CLOSED");
        assertFalse(closedJobs.isEmpty());
        Job closedJob = closedJobs.get(0);

        mvc.perform(post("/api/jobs/{id}/applications", closedJob.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateEmail\": \"ungvien.closed@example.com\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("JOB_CLOSED"));
    }

    @Test
    void applyToNonExistentJobReturns404NotFound() throws Exception {
        mvc.perform(post("/api/jobs/{id}/applications", 999999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateEmail\": \"ungvien.missing@example.com\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void applyDuplicateEmailToSameOpenJobReturns409AlreadyApplied() throws Exception {
        List<Job> openJobs = jobRepository.findByStatusOrderByIdAsc("OPEN");
        assertFalse(openJobs.isEmpty());
        Job openJob = openJobs.get(0);

        mvc.perform(post("/api/jobs/{id}/applications", openJob.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateEmail\": \"trung.email@example.com\"}"))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/jobs/{id}/applications", openJob.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateEmail\": \"trung.email@example.com\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("ALREADY_APPLIED"));
    }

    @Test
    void applyWithInvalidEmailReturns400ValidationFailed() throws Exception {
        List<Job> openJobs = jobRepository.findByStatusOrderByIdAsc("OPEN");
        assertFalse(openJobs.isEmpty());
        Job openJob = openJobs.get(0);

        mvc.perform(post("/api/jobs/{id}/applications", openJob.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateEmail\": \"khong-hop-le\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details", hasSize(greaterThan(0))));
    }

    @Test
    void applyNormalizesUppercaseEmailViaHttpAndWhitespaceInService() throws Exception {
        List<Job> openJobs = jobRepository.findByStatusOrderByIdAsc("OPEN");
        assertFalse(openJobs.isEmpty());
        Job openJob = openJobs.get(0);

        // Chữ hoa qua HTTP: @Email hợp lệ, ApplicationService chuẩn hóa về chữ thường
        mvc.perform(post("/api/jobs/{id}/applications", openJob.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateEmail\": \"UngVien.Hoa@Example.COM\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.candidateEmail").value("ungvien.hoa@example.com"))
                .andExpect(jsonPath("$.status").value("SUBMITTED"));

        mvc.perform(post("/api/jobs/{id}/applications", openJob.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateEmail\": \"ungvien.hoa@example.com\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("ALREADY_APPLIED"));

        // Khoảng trắng đầu/cuối qua HTTP bị @Email trên ApplyRequest từ chối (400 VALIDATION_FAILED)
        mvc.perform(post("/api/jobs/{id}/applications", openJob.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateEmail\": \"  UngVien.Space@Example.COM  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));

        // Khi gọi ApplicationService.apply trực tiếp, trim().toLowerCase() chuẩn hóa cả khoảng trắng + chữ hoa
        ApplicationResponse serviceRes = applicationService.apply(
                openJob.getId(), new ApplyRequest("  UngVien.Space@Example.COM  "));
        assertEquals("ungvien.space@example.com", serviceRes.candidateEmail());
        assertEquals("SUBMITTED", serviceRes.status());
    }
}
