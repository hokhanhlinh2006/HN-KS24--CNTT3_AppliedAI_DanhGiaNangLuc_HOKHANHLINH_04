package vn.rikkei.jobmatch;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.jobmatch.application.ApplicationRepository;
import vn.rikkei.jobmatch.application.JobApplication;
import vn.rikkei.jobmatch.job.Job;
import vn.rikkei.jobmatch.job.JobRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class JobApplicationsListTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private ApplicationRepository applicationRepository;

    private Job findOpenJobWithoutApplications() {
        return jobRepository.findByStatusOrderByIdAsc("OPEN").stream()
                .filter(j -> applicationRepository.findByJobIdOrderByAppliedAtAscIdAsc(j.getId()).isEmpty())
                .findFirst()
                .orElseThrow();
    }

    private JobApplication saveApp(Job job, String email, String status, LocalDateTime appliedAt) {
        JobApplication a = new JobApplication();
        a.setJob(job);
        a.setCandidateEmail(email);
        a.setStatus(status);
        a.setAppliedAt(appliedAt);
        return applicationRepository.saveAndFlush(a);
    }

    @Test
    void returnsAllApplicationsForJobWhenStatusOmittedOrBlank() throws Exception {
        Job job = findOpenJobWithoutApplications();
        LocalDateTime base = LocalDateTime.now().withNano(0);
        JobApplication a1 = saveApp(job, "f2.one@example.com", "SUBMITTED", base.minusHours(3));
        JobApplication a2 = saveApp(job, "f2.two@example.com", "REVIEWING", base.minusHours(2));
        JobApplication a3 = saveApp(job, "f2.three@example.com", "REJECTED", base.minusHours(1));

        mvc.perform(get("/api/jobs/{id}/applications", job.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].id", hasItems(
                        a1.getId().intValue(), a2.getId().intValue(), a3.getId().intValue())))
                .andExpect(jsonPath("$[*].jobId", everyItem(is(job.getId().intValue()))));

        mvc.perform(get("/api/jobs/{id}/applications", job.getId()).param("status", ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));
    }

    @Test
    void filtersByStatusWhenProvided() throws Exception {
        Job job = findOpenJobWithoutApplications();
        LocalDateTime base = LocalDateTime.now().withNano(0);
        JobApplication sub = saveApp(job, "f2.sub@example.com", "SUBMITTED", base.minusHours(2));
        JobApplication rev = saveApp(job, "f2.rev@example.com", "REVIEWING", base.minusHours(1));

        mvc.perform(get("/api/jobs/{id}/applications", job.getId()).param("status", "SUBMITTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(sub.getId()))
                .andExpect(jsonPath("$[0].status").value("SUBMITTED"));

        mvc.perform(get("/api/jobs/{id}/applications", job.getId()).param("status", "REVIEWING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(rev.getId()))
                .andExpect(jsonPath("$[0].status").value("REVIEWING"));
    }

    @Test
    void sortsByAppliedAtAscThenIdAsc() throws Exception {
        Job job = findOpenJobWithoutApplications();
        LocalDateTime older = LocalDateTime.now().withNano(0).minusHours(5);
        LocalDateTime sameTime = LocalDateTime.now().withNano(0).minusHours(2);
        LocalDateTime newer = LocalDateTime.now().withNano(0).minusHours(1);

        JobApplication newest = saveApp(job, "f2.newest@example.com", "SUBMITTED", newer);
        JobApplication tieFirst = saveApp(job, "f2.tie1@example.com", "REVIEWING", sameTime);
        JobApplication tieSecond = saveApp(job, "f2.tie2@example.com", "SUBMITTED", sameTime);
        JobApplication oldest = saveApp(job, "f2.oldest@example.com", "REJECTED", older);

        mvc.perform(get("/api/jobs/{id}/applications", job.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].id").value(oldest.getId()))
                .andExpect(jsonPath("$[1].id").value(tieFirst.getId()))
                .andExpect(jsonPath("$[2].id").value(tieSecond.getId()))
                .andExpect(jsonPath("$[3].id").value(newest.getId()));
    }

    @Test
    void nonExistentJobReturns404NotFound() throws Exception {
        mvc.perform(get("/api/jobs/{id}/applications", 999999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void invalidStatusReturns400BadRequest() throws Exception {
        List<Job> openJobs = jobRepository.findByStatusOrderByIdAsc("OPEN");
        assertFalse(openJobs.isEmpty());
        Job job = openJobs.get(0);

        for (String badStatus : List.of("UNKNOWN", "OPEN", "PENDING")) {
            mvc.perform(get("/api/jobs/{id}/applications", job.getId()).param("status", badStatus))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
        }
    }

    @Test
    void jobWithNoApplicationsReturns200EmptyArray() throws Exception {
        Job job = findOpenJobWithoutApplications();

        mvc.perform(get("/api/jobs/{id}/applications", job.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void jobWithApplicationsButNoMatchingStatusReturns200EmptyArray() throws Exception {
        Job job = findOpenJobWithoutApplications();
        saveApp(job, "f2.onlysub@example.com", "SUBMITTED", LocalDateTime.now().withNano(0));

        mvc.perform(get("/api/jobs/{id}/applications", job.getId()).param("status", "HIRED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }
}
