package vn.rikkei.jobmatch.ai;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

// AI-CHANGE: Đăng ký bean cấu hình LlmProperties đọc các thuộc tính llm.* từ biến môi trường cho toàn ứng dụng
@Configuration
@EnableConfigurationProperties(LlmProperties.class)
public class LlmConfig {
}
