package vn.rikkei.jobmatch.ai;

import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import vn.rikkei.jobmatch.job.Job;
import vn.rikkei.jobmatch.job.JobRepository;

@SpringBootTest
@AutoConfigureMockMvc
class AiMatchingTest {

    private static HttpServer fakeLlmServer;
    private static volatile int fakeStatus = 200;
    private static volatile String fakeReply = "{}";
    private static final AtomicInteger callCount = new AtomicInteger(0);
    private static final AtomicReference<String> lastAuthHeader = new AtomicReference<>("");
    private static final AtomicReference<String> lastRequestBody = new AtomicReference<>("");

    // AI-CHANGE: [J1, J2] Khởi tạo fake HTTP server thay cho LLM thật khi chạy test tự động
    @DynamicPropertySource
    static void configureFakeLlm(DynamicPropertyRegistry registry) throws Exception {
        fakeLlmServer = HttpServer.create(new InetSocketAddress(0), 0);
        fakeLlmServer.createContext("/chat/completions", exchange -> {
            callCount.incrementAndGet();
            lastAuthHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));
            lastRequestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));

            byte[] payload;
            if (fakeStatus == 200) {
                String json = new ObjectMapper().writeValueAsString(
                        Map.of("choices", List.of(Map.of("message",
                                Map.of("role", "assistant", "content", fakeReply)))));
                payload = json.getBytes(StandardCharsets.UTF_8);
            } else {
                payload = "{\"error\":\"upstream error\"}".getBytes(StandardCharsets.UTF_8);
            }
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(fakeStatus, payload.length);
            exchange.getResponseBody().write(payload);
            exchange.close();
        });
        fakeLlmServer.start();
        registry.add("llm.base-url", () -> "http://localhost:" + fakeLlmServer.getAddress().getPort());
        registry.add("llm.api-key", () -> "test-key-placeholder");
        registry.add("llm.model", () -> "gemini-2.5-flash");
        registry.add("llm.timeout-seconds", () -> "5");
    }

    @AfterAll
    static void stopFakeServer() {
        if (fakeLlmServer != null) {
            fakeLlmServer.stop(0);
        }
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void resetFakeState() {
        fakeStatus = 200;
        fakeReply = "{}";
        callCount.set(0);
        lastAuthHeader.set("");
        lastRequestBody.set("");
    }

    // AI-CHANGE: [J1, J2] Kiểm tra request hợp lệ: gửi đúng header/model/messages, không đưa Job CLOSED vào prompt và lấy title/company từ CSDL
    @Test
    void validRequestCallsFakeLlmWithOpenJobsOnlyAndMapsDbJobDetails() throws Exception {
        List<Job> openJobs = jobRepository.findByStatusOrderByIdAsc("OPEN");
        List<Job> closedJobs = jobRepository.findByStatusOrderByIdAsc("CLOSED");
        assertFalse(openJobs.isEmpty());
        assertFalse(closedJobs.isEmpty());

        Job targetOpen = openJobs.get(0);
        fakeReply = String.format(
                "{\"skills\":[\"Java\",\"Spring Boot\",\"SQL\"],\"level\":\"FRESHER\","
                        + "\"matches\":[{\"jobId\":%d,\"title\":\"Ten Gia Mao\",\"company\":\"Cong Ty Gia\",\"score\":92,\"reason\":\"Khớp Java và SQL\"}]}",
                targetOpen.getId());

        String cv = "Sinh viên năm cuối chuyên ngành CNTT, có 6 tháng thực tập Java, Spring Boot và SQL.";
        String requestPayload = objectMapper.writeValueAsString(Map.of("cv", cv, "limit", 2));

        mvc.perform(post("/api/ai/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skills", hasSize(3)))
                .andExpect(jsonPath("$.skills[0]").value("Java"))
                .andExpect(jsonPath("$.level").value("FRESHER"))
                .andExpect(jsonPath("$.model").value("gemini-2.5-flash"))
                .andExpect(jsonPath("$.matches", hasSize(1)))
                .andExpect(jsonPath("$.matches[0].jobId").value(targetOpen.getId()))
                .andExpect(jsonPath("$.matches[0].title").value(targetOpen.getTitle()))
                .andExpect(jsonPath("$.matches[0].company").value(targetOpen.getCompany()))
                .andExpect(jsonPath("$.matches[0].score").value(92))
                .andExpect(jsonPath("$.matches[0].reason").value("Khớp Java và SQL"));

        assertEquals(1, callCount.get());
        assertEquals("Bearer test-key-placeholder", lastAuthHeader.get());

        JsonNode llmReq = objectMapper.readTree(lastRequestBody.get());
        assertEquals("gemini-2.5-flash", llmReq.path("model").asText());
        assertEquals("json_object", llmReq.path("response_format").path("type").asText());
        assertEquals(2, llmReq.path("messages").size());
        assertEquals("system", llmReq.path("messages").path(0).path("role").asText());
        assertEquals("user", llmReq.path("messages").path(1).path("role").asText());

        String systemMsg = llmReq.path("messages").path(0).path("content").asText();
        String userMsg = llmReq.path("messages").path(1).path("content").asText();
        assertFalse(systemMsg.contains(cv));
        assertTrue(userMsg.contains(cv));
        assertTrue(userMsg.contains(targetOpen.getTitle()));
        for (Job closed : closedJobs) {
            assertFalse(userMsg.contains(closed.getTitle()));
        }
    }

    // AI-CHANGE: [J1] Kiểm tra CV hoặc limit không hợp lệ trả 400 VALIDATION_FAILED và tuyệt đối không gọi LLM
    @Test
    void invalidCvOrLimitReturns400ValidationFailedWithoutCallingLlm() throws Exception {
        String tooShort = "CV qua ngan";
        String whitespaceOnly = " ".repeat(60);
        String tooLong = "A".repeat(6001);
        String validCv = "Sinh viên năm cuối chuyên ngành CNTT, có kinh nghiệm Java, Spring Boot và cơ sở dữ liệu SQL.";

        for (String body : List.of(
                objectMapper.writeValueAsString(Map.of("cv", tooShort)),
                objectMapper.writeValueAsString(Map.of("cv", whitespaceOnly)),
                objectMapper.writeValueAsString(Map.of("cv", tooLong)),
                "{}",
                objectMapper.writeValueAsString(Map.of("cv", validCv, "limit", 0)),
                objectMapper.writeValueAsString(Map.of("cv", validCv, "limit", 6)))) {
            mvc.perform(post("/api/ai/match")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.details", hasSize(greaterThan(0))));
        }

        assertEquals(0, callCount.get());
    }

    // AI-CHANGE: [J1] Kiểm tra lỗi HTTP từ LLM hoặc JSON hỏng được xử lý có kiểm soát (503/502), không phát sinh HTTP 500
    @Test
    void llmErrorsAreHandledWithoutHttp500() throws Exception {
        String validCv = "Sinh viên năm cuối chuyên ngành CNTT, có kinh nghiệm Java, Spring Boot và cơ sở dữ liệu SQL.";
        String payload = objectMapper.writeValueAsString(Map.of("cv", validCv));

        fakeStatus = 503;
        mvc.perform(post("/api/ai/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.error").value("AI_UNAVAILABLE"));

        fakeStatus = 200;
        fakeReply = "day khong phai json";
        mvc.perform(post("/api/ai/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.status").value(502))
                .andExpect(jsonPath("$.error").value("AI_BAD_OUTPUT"));
    }
}
