package vn.rikkei.jobmatch.ai;

import java.util.List;

// AI-CHANGE: [J1] Response DTO trả về kỹ năng, cấp độ ước lượng, danh sách tin gợi ý (title/company từ CSDL) và model cấu hình
public record AiMatchResponse(
        List<String> skills,
        String level,
        List<MatchItem> matches,
        String model) {

    public record MatchItem(
            Long jobId,
            String title,
            String company,
            int score,
            String reason) {
    }
}
