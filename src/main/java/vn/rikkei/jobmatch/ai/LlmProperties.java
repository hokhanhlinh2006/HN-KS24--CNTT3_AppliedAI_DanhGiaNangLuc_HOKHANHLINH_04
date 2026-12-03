package vn.rikkei.jobmatch.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Cấu hình dịch vụ LLM đọc từ các thuộc tính {@code llm.*} trong application.properties
 * (ánh xạ từ biến môi trường {@code LLM_BASE_URL}, {@code LLM_API_KEY}, {@code LLM_MODEL}, {@code LLM_TIMEOUT_SECONDS}).
 */
// AI-CHANGE: Ánh xạ các biến môi trường LLM_BASE_URL, LLM_API_KEY, LLM_MODEL, LLM_TIMEOUT_SECONDS sang nhóm thuộc tính llm.*
@ConfigurationProperties(prefix = "llm")
public class LlmProperties {

    // AI-CHANGE: Timeout mặc định 20 giây khi biến môi trường LLM_TIMEOUT_SECONDS không được cấu hình hoặc <= 0
    public static final int DEFAULT_TIMEOUT_SECONDS = 20;

    private String baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai";
    private String apiKey = "";
    private String model = "gemini-2.5-flash";
    private int timeoutSeconds = DEFAULT_TIMEOUT_SECONDS;

    public String getBaseUrl() {
        return baseUrl;
    }

    // AI-CHANGE: Chuẩn hóa baseUrl (cắt khoảng trắng và dấu / ở cuối) ngay khi nạp cấu hình để ghép /chat/completions không tạo //chat/completions
    public void setBaseUrl(String baseUrl) {
        this.baseUrl = normalizeBaseUrl(baseUrl);
    }

    // AI-CHANGE: Trả về baseUrl đã chuẩn hóa loại bỏ dấu / thừa ở cuối
    public String getNormalizedBaseUrl() {
        return normalizeBaseUrl(this.baseUrl);
    }

    private static String normalizeBaseUrl(String url) {
        if (url == null) {
            return "";
        }
        String trimmed = url.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    // AI-CHANGE: Đảm bảo timeout luôn mặc định 20 giây nếu cấu hình <= 0
    public int getTimeoutSeconds() {
        return timeoutSeconds > 0 ? timeoutSeconds : DEFAULT_TIMEOUT_SECONDS;
    }

    public void setTimeoutSeconds(int timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds;
    }

    public boolean hasApiKey() {
        return apiKey != null && !apiKey.isBlank();
    }

    // AI-CHANGE: Che API key trong toString() để không làm lộ bí mật qua log hoặc thông báo lỗi
    @Override
    public String toString() {
        String maskedKey = hasApiKey() ? "***" : "<empty>";
        return "LlmProperties{baseUrl='" + baseUrl + "', apiKey='" + maskedKey
                + "', model='" + model + "', timeoutSeconds=" + getTimeoutSeconds() + "}";
    }
}
