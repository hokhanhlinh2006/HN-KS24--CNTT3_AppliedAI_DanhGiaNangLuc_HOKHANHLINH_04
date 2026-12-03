package vn.rikkei.jobmatch.ai;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// AI-CHANGE: [J1] Request DTO cho POST /api/ai/match kiểm tra cv (bắt buộc, 50-6000 ký tự, không chỉ khoảng trắng) và limit (1-5, mặc định 3)
public record AiMatchRequest(
        @NotBlank(message = "cv là bắt buộc")
        @Size(min = 50, max = 6000, message = "cv phải có từ 50 đến 6000 ký tự")
        String cv,
        @Min(value = 1, message = "limit phải từ 1 đến 5")
        @Max(value = 5, message = "limit phải từ 1 đến 5")
        Integer limit) {

    // AI-CHANGE: [J1] Trả về limit mặc định là 3 nếu người dùng không truyền
    public int effectiveLimit() {
        return limit != null ? limit : 3;
    }
}
