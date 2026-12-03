package vn.rikkei.jobmatch;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
class JobSkillSearchTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JobRepository jobRepository;

    @Test
    void filterBySkillLowercaseMatchesSubstring() throws Exception {
        mvc.perform(get("/api/jobs").param("skill", "java"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].title",
                        hasItems("Thực tập sinh Java", "Fresher Frontend React")));
    }

    @Test
    void filterBySkillUppercaseMatchesSubstring() throws Exception {
        mvc.perform(get("/api/jobs").param("skill", "JAVA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].title",
                        hasItems("Thực tập sinh Java", "Fresher Frontend React")));
    }

    @Test
    void filterBySqlMatchesAllJobsContainingSql() throws Exception {
        mvc.perform(get("/api/jobs").param("skill", "sql"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].title",
                        hasItems("Thực tập sinh Java", "Fresher Data Analyst")));
    }

    @Test
    void withoutSkillDoesNotFilterBySkill() throws Exception {
        List<Job> openJobs = jobRepository.findByStatusOrderByIdAsc("OPEN");
        List<Job> closedJobs = jobRepository.findByStatusOrderByIdAsc("CLOSED");
        String[] openTitles = openJobs.stream().map(Job::getTitle).toArray(String[]::new);

        var result = mvc.perform(get("/api/jobs").param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(openJobs.size()))
                .andExpect(jsonPath("$.content", hasSize(openJobs.size())))
                .andExpect(jsonPath("$.content[*].status", everyItem(is("OPEN"))))
                .andExpect(jsonPath("$.content[*].title", hasItems(openTitles)));

        for (Job closed : closedJobs) {
            result.andExpect(jsonPath("$.content[*].id", not(hasItems(closed.getId().intValue()))));
        }
    }

    @Test
    void filterByLevelAndSkillCombined() throws Exception {
        mvc.perform(get("/api/jobs").param("level", "fresher").param("skill", "sql"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[*].level", everyItem(containsString("FRESHER"))))
                .andExpect(jsonPath("$.content[0].title").value("Fresher Data Analyst"));
    }

    @Test
    void filterBySkillSupportsPaginationAndOrdering() throws Exception {
        mvc.perform(get("/api/jobs")
                        .param("skill", "sql")
                        .param("page", "0")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].title").value("Thực tập sinh Java"));

        mvc.perform(get("/api/jobs")
                        .param("skill", "sql")
                        .param("page", "1")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].title").value("Fresher Data Analyst"));
    }
}
