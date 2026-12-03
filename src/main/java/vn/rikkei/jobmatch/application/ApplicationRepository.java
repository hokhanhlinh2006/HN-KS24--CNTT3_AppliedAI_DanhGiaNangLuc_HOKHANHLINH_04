package vn.rikkei.jobmatch.application;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import vn.rikkei.jobmatch.job.JobRepository;

public interface ApplicationRepository extends JpaRepository<JobApplication, Long> {

    boolean existsByJobIdAndCandidateEmailIgnoreCase(Long jobId, String candidateEmail);

    List<JobApplication> findByJobIdOrderByAppliedAtAscIdAsc(Long jobId);

    // AI-CHANGE: [F2] Truy vấn hồ sơ theo jobId và status, sắp xếp appliedAt tăng dần rồi id tăng dần
    List<JobApplication> findByJobIdAndStatusOrderByAppliedAtAscIdAsc(Long jobId, String status);

    // AI-CHANGE: [F3] Đếm tổng số hồ sơ (mọi trạng thái hồ sơ và tin OPEN/CLOSED) theo cấp độ Job
    @Query("select a.job.level as level, count(a) as count from JobApplication a group by a.job.level")
    List<JobRepository.LevelCount> countApplicationsByJobLevel();
}
