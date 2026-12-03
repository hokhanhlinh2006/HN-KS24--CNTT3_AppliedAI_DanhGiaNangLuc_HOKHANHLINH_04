package vn.rikkei.jobmatch.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.ResourcePropertySource;

@SpringBootTest
class LlmConfigTest {

    @Autowired
    private LlmProperties llmProperties;

    private LlmProperties bindWithEnv(Map<String, Object> envVars) throws Exception {
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        env.getPropertySources().addLast(new SystemEnvironmentPropertySource(
                StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME, envVars));
        env.getPropertySources().addLast(new ResourcePropertySource(
                new ClassPathResource("application.properties")));
        return Binder.get(env).bind("llm", LlmProperties.class).get();
    }

    // AI-CHANGE: Nhóm test mặc định - ứng dụng khởi động bình thường khi chưa có LLM_API_KEY và dùng timeout mặc định 20 giây
    @Test
    void applicationStartsWithoutApiKeyAndUsesDefaultValues() {
        assertNotNull(llmProperties);
        assertEquals("https://generativelanguage.googleapis.com/v1beta/openai", llmProperties.getBaseUrl());
        assertEquals("gemini-2.5-flash", llmProperties.getModel());
        assertEquals(20, llmProperties.getTimeoutSeconds());
        assertFalse(llmProperties.hasApiKey());
    }

    // AI-CHANGE: Nhóm test Gemini - kiểm tra đọc đủ 4 biến môi trường cho cấu hình tương thích OpenAI của Gemini và che API key trong toString()
    @Test
    void readsAllFourEnvVarsForGeminiCompatibleConfig() throws Exception {
        String sampleToken = "unit-test-placeholder-token";
        LlmProperties bound = bindWithEnv(Map.of(
                "LLM_BASE_URL", "https://generativelanguage.googleapis.com/v1beta/openai",
                "LLM_API_KEY", sampleToken,
                "LLM_MODEL", "gemini-2.5-flash",
                "LLM_TIMEOUT_SECONDS", "35"
        ));

        assertEquals("https://generativelanguage.googleapis.com/v1beta/openai", bound.getBaseUrl());
        assertEquals(sampleToken, bound.getApiKey());
        assertTrue(bound.hasApiKey());
        assertEquals("gemini-2.5-flash", bound.getModel());
        assertEquals(35, bound.getTimeoutSeconds());
        assertFalse(bound.toString().contains(sampleToken));
        assertTrue(bound.toString().contains("***"));
    }

    // AI-CHANGE: Nhóm test Groq - kiểm tra đọc đủ 4 biến môi trường cho cấu hình Groq (llama-3.3-70b-versatile)
    @Test
    void readsAllFourEnvVarsForGroqCompatibleConfig() throws Exception {
        String sampleToken = "unit-test-groq-placeholder";
        LlmProperties bound = bindWithEnv(Map.of(
                "LLM_BASE_URL", "https://api.groq.com/openai/v1",
                "LLM_API_KEY", sampleToken,
                "LLM_MODEL", "llama-3.3-70b-versatile",
                "LLM_TIMEOUT_SECONDS", "45"
        ));

        assertEquals("https://api.groq.com/openai/v1", bound.getBaseUrl());
        assertEquals(sampleToken, bound.getApiKey());
        assertEquals("llama-3.3-70b-versatile", bound.getModel());
        assertEquals(45, bound.getTimeoutSeconds());
    }

    // AI-CHANGE: Nhóm test mặc định - kiểm tra timeout mặc định 20 giây khi thiếu LLM_TIMEOUT_SECONDS và chuẩn hóa bỏ dấu / cuối ở baseUrl
    @Test
    void defaultsTimeoutTo20WhenNotConfigured() throws Exception {
        LlmProperties bound = bindWithEnv(Map.of(
                "LLM_BASE_URL", "https://api.groq.com/openai/v1///",
                "LLM_MODEL", "llama-3.3-70b-versatile"
        ));

        assertEquals("https://api.groq.com/openai/v1", bound.getBaseUrl());
        assertEquals("https://api.groq.com/openai/v1", bound.getNormalizedBaseUrl());
        assertEquals("https://api.groq.com/openai/v1/chat/completions",
                bound.getNormalizedBaseUrl() + "/chat/completions");
        assertEquals(20, bound.getTimeoutSeconds());
        assertFalse(bound.hasApiKey());
    }
}
