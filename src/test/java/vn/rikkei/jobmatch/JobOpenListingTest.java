package vn.rikkei.jobmatch;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import vn.rikkei.jobmatch.job.Job;
import vn.rikkei.jobmatch.job.JobRepository;

@SpringBootTest
@AutoConfigureMockMvc
class JobOpenListingTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JobRepository jobRepository;

    @Test
    void listWithoutParamsReturnsOnlyOpenJobs() throws Exception {
        List<Job> openJobs = jobRepository.findByStatusOrderByIdAsc("OPEN");
        List<Job> closedJobs = jobRepository.findByStatusOrderByIdAsc("CLOSED");
        assertFalse(openJobs.isEmpty());
        assertFalse(closedJobs.isEmpty());

        var res = mvc.perform(get("/api/jobs").param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(openJobs.size()))
                .andExpect(jsonPath("$.content[*].status", everyItem(is("OPEN"))));

        for (Job closed : closedJobs) {
            res.andExpect(jsonPath("$.content[*].id", not(hasItem(closed.getId().intValue()))));
        }
    }

    @Test
    void closedJobDoesNotAppearEvenWhenMatchedBySkillOrLevel() throws Exception {
        List<Job> closedJobs = jobRepository.findByStatusOrderByIdAsc("CLOSED");
        assertFalse(closedJobs.isEmpty());
        Job closed = closedJobs.get(0);
        String closedSkill = closed.getSkills().split(",")[0].trim().toLowerCase();

        mvc.perform(get("/api/jobs").param("skill", closedSkill))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].status", everyItem(is("OPEN"))))
                .andExpect(jsonPath("$.content[*].id", not(hasItem(closed.getId().intValue()))));

        mvc.perform(get("/api/jobs").param("level", closed.getLevel()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].status", everyItem(is("OPEN"))))
                .andExpect(jsonPath("$.content[*].id", not(hasItem(closed.getId().intValue()))));
    }

    @Test
    void filterByLevelFresherAndCombinedLevelSkillReturnOnlyOpenJobs() throws Exception {
        List<Job> openFresher = jobRepository.findByStatusOrderByIdAsc("OPEN").stream()
                .filter(j -> "FRESHER".equals(j.getLevel()))
                .toList();

        mvc.perform(get("/api/jobs").param("level", "FRESHER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(openFresher.size()))
                .andExpect(jsonPath("$.content[*].level", everyItem(is("FRESHER"))))
                .andExpect(jsonPath("$.content[*].status", everyItem(is("OPEN"))));

        mvc.perform(get("/api/jobs").param("level", "FRESHER").param("skill", "sql"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].level", everyItem(is("FRESHER"))))
                .andExpect(jsonPath("$.content[*].status", everyItem(is("OPEN"))))
                .andExpect(jsonPath("$.content[*].title", hasItems("Fresher Data Analyst")));
    }

    @Test
    void paginationCountsOnlyOpenJobsAndPreservesOrder() throws Exception {
        List<Job> expectedOrder = jobRepository.findByStatusOrderByIdAsc("OPEN").stream()
                .sorted(Comparator.comparing(Job::getPostedAt).reversed()
                        .thenComparing(Job::getId, Comparator.reverseOrder()))
                .toList();
        int totalOpen = expectedOrder.size();
        int pageSize = 2;
        int expectedPages = (int) Math.ceil((double) totalOpen / pageSize);

        mvc.perform(get("/api/jobs").param("page", "0").param("size", String.valueOf(pageSize)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(totalOpen))
                .andExpect(jsonPath("$.totalPages").value(expectedPages))
                .andExpect(jsonPath("$.content", hasSize(Math.min(pageSize, totalOpen))))
                .andExpect(jsonPath("$.content[0].id").value(expectedOrder.get(0).getId()))
                .andExpect(jsonPath("$.content[1].id").value(expectedOrder.get(1).getId()));

        mvc.perform(get("/api/jobs").param("page", "1").param("size", String.valueOf(pageSize)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(totalOpen))
                .andExpect(jsonPath("$.totalPages").value(expectedPages))
                .andExpect(jsonPath("$.content[*].status", everyItem(is("OPEN"))))
                .andExpect(jsonPath("$.content[0].id").value(expectedOrder.get(2).getId()));
    }

    @Test
    void getJobByIdStillReturnsClosedJob() throws Exception {
        List<Job> closedJobs = jobRepository.findByStatusOrderByIdAsc("CLOSED");
        assertFalse(closedJobs.isEmpty());
        Job closed = closedJobs.get(0);

        mvc.perform(get("/api/jobs/{id}", closed.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(closed.getId()))
                .andExpect(jsonPath("$.title").value(closed.getTitle()))
                .andExpect(jsonPath("$.status").value("CLOSED"));
    }
}
