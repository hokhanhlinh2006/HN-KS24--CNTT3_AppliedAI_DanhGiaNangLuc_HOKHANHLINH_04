package vn.rikkei.jobmatch.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

// AI-CHANGE: [F1] Validate status đầu vào chỉ nhận SUBMITTED, REVIEWING, REJECTED, HIRED (sai trả 400 VALIDATION_FAILED)
public record UpdateApplicationStatusRequest(
        @NotBlank(message = "status là bắt buộc")
        @Pattern(regexp = "SUBMITTED|REVIEWING|REJECTED|HIRED",
                message = "status chỉ nhận SUBMITTED, REVIEWING, REJECTED, HIRED")
        String status) {
}
