package vn.rikkei.jobmatch.job;

import java.util.List;

// AI-CHANGE: [F3] DTO trả về thống kê theo cấp độ gồm openJobs và tổng applications
public record JobStatsResponse(List<LevelStats> byLevel) {

    public record LevelStats(String level, long openJobs, long applications) {
    }
}
