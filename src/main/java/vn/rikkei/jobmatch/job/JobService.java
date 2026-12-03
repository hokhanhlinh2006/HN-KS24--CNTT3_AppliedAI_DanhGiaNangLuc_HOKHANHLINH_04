package vn.rikkei.jobmatch.job;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.jobmatch.application.ApplicationRepository;
import vn.rikkei.jobmatch.common.BadRequestException;
import vn.rikkei.jobmatch.common.PageResponse;
import vn.rikkei.jobmatch.common.ResourceNotFoundException;

@Service
@Transactional(readOnly = true)
public class JobService {

    // AI-CHANGE: [F3] Danh sách 4 cấp độ cố định theo đúng thứ tự trả về thống kê
    private static final List<String> STATS_LEVELS = List.of("INTERN", "FRESHER", "JUNIOR", "MIDDLE");

    private final JobRepository jobRepository;
    private final ApplicationRepository applicationRepository;

    public JobService(JobRepository jobRepository, ApplicationRepository applicationRepository) {
        this.jobRepository = jobRepository;
        this.applicationRepository = applicationRepository;
    }

    public PageResponse<JobResponse> search(String level, String skill, int page, int size) {
        if (page < 0 || size < 1 || size > 50) {
            throw new BadRequestException("page phải >= 0, size từ 1 đến 50");
        }
        String lv = level == null || level.isBlank() ? null : level.trim().toUpperCase();
        String sk = skill == null || skill.isBlank() ? null : skill.trim();
        PageRequest p = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "postedAt", "id"));
        return PageResponse.from(jobRepository.search(lv, sk, p).map(JobResponse::from));
    }

    // AI-CHANGE: [B2] Chi tiết tin tuyển dụng vẫn trả về cả tin CLOSED (không lọc theo status OPEN như danh sách)
    public JobResponse getById(Long id) {
        return jobRepository.findById(id).map(JobResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tin tuyển dụng id=" + id));
    }

    /** Thống kê theo đủ 4 cấp độ: openJobs (chỉ OPEN) và applications (mọi trạng thái hồ sơ & tin). */
    public JobStatsResponse getStats() {
        Map<String, Long> openJobsByLevel = jobRepository.countOpenJobsByLevel().stream()
                .collect(Collectors.toMap(
                        row -> row.getLevel().toUpperCase(),
                        JobRepository.LevelCount::getCount,
                        Long::sum));
        Map<String, Long> appsByLevel = applicationRepository.countApplicationsByJobLevel().stream()
                .collect(Collectors.toMap(
                        row -> row.getLevel().toUpperCase(),
                        JobRepository.LevelCount::getCount,
                        Long::sum));
        // AI-CHANGE: [F3] Tổng hợp số tin OPEN và tổng số hồ sơ (mọi trạng thái) cho đủ 4 cấp độ, thiếu dữ liệu trả 0
        List<JobStatsResponse.LevelStats> byLevel = STATS_LEVELS.stream()
                .map(lv -> new JobStatsResponse.LevelStats(
                        lv,
                        openJobsByLevel.getOrDefault(lv, 0L),
                        appsByLevel.getOrDefault(lv, 0L)))
                .toList();
        return new JobStatsResponse(byLevel);
    }
}
