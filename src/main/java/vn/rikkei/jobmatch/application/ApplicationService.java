package vn.rikkei.jobmatch.application;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.jobmatch.common.BadRequestException;
import vn.rikkei.jobmatch.common.BusinessException;
import vn.rikkei.jobmatch.common.ResourceNotFoundException;
import vn.rikkei.jobmatch.job.Job;
import vn.rikkei.jobmatch.job.JobRepository;

@Service
@Transactional
public class ApplicationService {

    // AI-CHANGE: [F2] Tập trạng thái hồ sơ hợp lệ để kiểm tra tham số lọc status
    private static final Set<String> VALID_STATUSES = Set.of("SUBMITTED", "REVIEWING", "REJECTED", "HIRED");

    // AI-CHANGE: [F1] Quy định các bước chuyển trạng thái hợp lệ của hồ sơ ứng tuyển
    private static final Map<String, Set<String>> ALLOWED_TRANSITIONS = Map.of(
            "SUBMITTED", Set.of("REVIEWING", "REJECTED"),
            "REVIEWING", Set.of("REJECTED", "HIRED")
    );

    private final ApplicationRepository applicationRepository;
    private final JobRepository jobRepository;

    public ApplicationService(ApplicationRepository applicationRepository, JobRepository jobRepository) {
        this.applicationRepository = applicationRepository;
        this.jobRepository = jobRepository;
    }

    public ApplicationResponse apply(Long jobId, ApplyRequest req) {
        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tin tuyển dụng id=" + jobId));
        // AI-CHANGE: [B3] Chặn ứng tuyển vào tin tuyển dụng đã đóng (CLOSED), trả 409 JOB_CLOSED
        if (!"OPEN".equals(job.getStatus())) {
            throw new BusinessException(HttpStatus.CONFLICT, "JOB_CLOSED", "Tin tuyển dụng đã đóng");
        }
        String email = req.candidateEmail().trim().toLowerCase();
        if (applicationRepository.existsByJobIdAndCandidateEmailIgnoreCase(jobId, email)) {
            throw new BusinessException(HttpStatus.CONFLICT, "ALREADY_APPLIED", "Ứng viên đã nộp hồ sơ cho tin này");
        }
        JobApplication a = new JobApplication();
        a.setJob(job);
        a.setCandidateEmail(email);
        a.setStatus("SUBMITTED");
        a.setAppliedAt(LocalDateTime.now().withNano(0));
        return ApplicationResponse.from(applicationRepository.save(a));
    }

    /** Cập nhật trạng thái hồ sơ; đóng tin tuyển dụng tương ứng nếu chuyển sang HIRED. */
    public ApplicationResponse updateStatus(Long id, UpdateApplicationStatusRequest req) {
        JobApplication application = applicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ ứng tuyển id=" + id));
        String current = application.getStatus();
        String next = req.status();
        // AI-CHANGE: [F1] Kiểm tra bước chuyển trạng thái hợp lệ, không hợp lệ trả 409 INVALID_TRANSITION
        Set<String> allowed = ALLOWED_TRANSITIONS.getOrDefault(current, Set.of());
        if (!allowed.contains(next)) {
            throw new BusinessException(HttpStatus.CONFLICT, "INVALID_TRANSITION",
                    "Không thể chuyển trạng thái từ " + current + " sang " + next);
        }
        // AI-CHANGE: [F1] Cập nhật trạng thái hồ sơ và tự động đóng tin (CLOSED) khi chuyển sang HIRED trong cùng transaction
        application.setStatus(next);
        if ("HIRED".equals(next)) {
            application.getJob().setStatus("CLOSED");
        }
        return ApplicationResponse.from(applicationRepository.save(application));
    }

    /** Lấy danh sách hồ sơ của một tin (lọc theo status nếu có), sắp theo appliedAt tăng dần rồi id tăng dần. */
    @Transactional(readOnly = true)
    public List<ApplicationResponse> listByJob(Long jobId, String status) {
        // AI-CHANGE: [F2] Kiểm tra tham số lọc status tùy chọn, giá trị lạ trả 400 BAD_REQUEST
        String normalizedStatus = status == null || status.isBlank() ? null : status.trim().toUpperCase();
        if (normalizedStatus != null && !VALID_STATUSES.contains(normalizedStatus)) {
            throw new BadRequestException("status không hợp lệ: " + status);
        }
        // AI-CHANGE: [F2] Kiểm tra Job tồn tại (404 NOT_FOUND), lọc theo status nếu có, sắp xếp appliedAt ASC rồi id ASC (trả [] nếu rỗng)
        jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tin tuyển dụng id=" + jobId));
        List<JobApplication> apps = normalizedStatus == null
                ? applicationRepository.findByJobIdOrderByAppliedAtAscIdAsc(jobId)
                : applicationRepository.findByJobIdAndStatusOrderByAppliedAtAscIdAsc(jobId, normalizedStatus);
        return apps.stream().map(ApplicationResponse::from).toList();
    }
}
