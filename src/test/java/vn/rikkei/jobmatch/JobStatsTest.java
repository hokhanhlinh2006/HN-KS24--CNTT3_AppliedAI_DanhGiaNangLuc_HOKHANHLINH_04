package vn.rikkei.jobmatch;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManager;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.jobmatch.application.ApplicationRepository;
import vn.rikkei.jobmatch.application.JobApplication;
import vn.rikkei.jobmatch.job.Job;
import vn.rikkei.jobmatch.job.JobRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class JobStatsTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private ApplicationRepository applicationRepository;

    private void clearTables() {
        jdbcTemplate.update("DELETE FROM applications");
        jdbcTemplate.update("DELETE FROM jobs");
        entityManager.clear();
    }

    private long insertJob(String title, String level, String status) {
        jdbcTemplate.update(
                "INSERT INTO jobs (title, company, level, skills, salary_min, salary_max, status, posted_at) "
                        + "VALUES (?, 'Test Co', ?, 'Java', 5000000, 10000000, ?, ?)",
                title, level, status, Date.valueOf(LocalDate.now()));
        Long id = jdbcTemplate.queryForObject("SELECT MAX(id) FROM jobs", Long.class);
        return id == null ? 0L : id;
    }

    private void insertApplication(long jobId, String email, String status) {
        jdbcTemplate.update(
                "INSERT INTO applications (job_id, candidate_email, status, applied_at) VALUES (?, ?, ?, ?)",
                jobId, email, status, Timestamp.valueOf(LocalDateTime.now().withNano(0)));
    }

    @Test
    void returnsAllFourLevelsInOrderWithZerosWhenDatabaseEmpty() throws Exception {
        clearTables();

        mvc.perform(get("/api/jobs/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.byLevel", hasSize(4)))
                .andExpect(jsonPath("$.byLevel[0].level").value("INTERN"))
                .andExpect(jsonPath("$.byLevel[0].openJobs").value(0))
                .andExpect(jsonPath("$.byLevel[0].applications").value(0))
                .andExpect(jsonPath("$.byLevel[1].level").value("FRESHER"))
                .andExpect(jsonPath("$.byLevel[1].openJobs").value(0))
                .andExpect(jsonPath("$.byLevel[1].applications").value(0))
                .andExpect(jsonPath("$.byLevel[2].level").value("JUNIOR"))
                .andExpect(jsonPath("$.byLevel[2].openJobs").value(0))
                .andExpect(jsonPath("$.byLevel[2].applications").value(0))
                .andExpect(jsonPath("$.byLevel[3].level").value("MIDDLE"))
                .andExpect(jsonPath("$.byLevel[3].openJobs").value(0))
                .andExpect(jsonPath("$.byLevel[3].applications").value(0));
    }

    @Test
    void countsOpenJobsAndAllApplicationsAcrossJobAndApplicationStatuses() throws Exception {
        clearTables();

        // INTERN: 1 OPEN (2 apps: SUBMITTED, REVIEWING) + 1 CLOSED (2 apps: REJECTED, HIRED) -> openJobs=1, applications=4
        long internOpen = insertJob("Intern Open", "INTERN", "OPEN");
        long internClosed = insertJob("Intern Closed", "INTERN", "CLOSED");
        insertApplication(internOpen, "a1@example.com", "SUBMITTED");
        insertApplication(internOpen, "a2@example.com", "REVIEWING");
        insertApplication(internClosed, "a3@example.com", "REJECTED");
        insertApplication(internClosed, "a4@example.com", "HIRED");

        // FRESHER: 2 OPEN, 0 apps -> openJobs=2, applications=0
        insertJob("Fresher Open 1", "FRESHER", "OPEN");
        insertJob("Fresher Open 2", "FRESHER", "OPEN");

        // JUNIOR: 0 OPEN, 1 CLOSED với 1 app HIRED -> openJobs=0, applications=1
        long juniorClosed = insertJob("Junior Closed", "JUNIOR", "CLOSED");
        insertApplication(juniorClosed, "a5@example.com", "HIRED");

        // MIDDLE: không có job -> openJobs=0, applications=0

        mvc.perform(get("/api/jobs/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.byLevel", hasSize(4)))
                .andExpect(jsonPath("$.byLevel[0].level").value("INTERN"))
                .andExpect(jsonPath("$.byLevel[0].openJobs").value(1))
                .andExpect(jsonPath("$.byLevel[0].applications").value(4))
                .andExpect(jsonPath("$.byLevel[1].level").value("FRESHER"))
                .andExpect(jsonPath("$.byLevel[1].openJobs").value(2))
                .andExpect(jsonPath("$.byLevel[1].applications").value(0))
                .andExpect(jsonPath("$.byLevel[2].level").value("JUNIOR"))
                .andExpect(jsonPath("$.byLevel[2].openJobs").value(0))
                .andExpect(jsonPath("$.byLevel[2].applications").value(1))
                .andExpect(jsonPath("$.byLevel[3].level").value("MIDDLE"))
                .andExpect(jsonPath("$.byLevel[3].openJobs").value(0))
                .andExpect(jsonPath("$.byLevel[3].applications").value(0));
    }

    @Test
    void matchesCurrentDatabaseStateDynamicallyWithoutHardcoding() throws Exception {
        List<Job> allJobs = jobRepository.findAll();
        List<JobApplication> allApps = applicationRepository.findAll();

        Map<String, Long> expectedOpen = allJobs.stream()
                .filter(j -> "OPEN".equals(j.getStatus()))
                .collect(Collectors.groupingBy(Job::getLevel, Collectors.counting()));
        Map<String, Long> expectedApps = allApps.stream()
                .collect(Collectors.groupingBy(a -> a.getJob().getLevel(), Collectors.counting()));

        List<String> levels = List.of("INTERN", "FRESHER", "JUNIOR", "MIDDLE");
        var res = mvc.perform(get("/api/jobs/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.byLevel", hasSize(4)));

        for (int i = 0; i < levels.size(); i++) {
            String lv = levels.get(i);
            res.andExpect(jsonPath("$.byLevel[" + i + "].level").value(lv))
                    .andExpect(jsonPath("$.byLevel[" + i + "].openJobs").value(expectedOpen.getOrDefault(lv, 0L)))
                    .andExpect(jsonPath("$.byLevel[" + i + "].applications").value(expectedApps.getOrDefault(lv, 0L)));
        }
    }
}
