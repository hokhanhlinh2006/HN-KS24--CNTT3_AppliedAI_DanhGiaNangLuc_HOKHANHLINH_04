package vn.rikkei.jobmatch.job;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JobRepository extends JpaRepository<Job, Long> {

    /** Chỉ trả các tin OPEN; level, skill null nghĩa là không lọc. */
    // AI-CHANGE: [B1, B2] Chỉ liệt kê tin có status OPEN và lọc skill theo chuỗi con không phân biệt hoa/thường
    @Query("select j from Job j where j.status = 'OPEN' "
            + "and (:level is null or j.level = :level) "
            + "and (:skill is null or lower(j.skills) like lower(concat('%', :skill, '%')))")
    Page<Job> search(@Param("level") String level, @Param("skill") String skill, Pageable pageable);

    List<Job> findByStatusOrderByIdAsc(String status);

    // AI-CHANGE: [F3] Đếm số tin có status OPEN theo từng cấp độ
    @Query("select j.level as level, count(j) as count from Job j where j.status = 'OPEN' group by j.level")
    List<LevelCount> countOpenJobsByLevel();

    interface LevelCount {
        String getLevel();

        long getCount();
    }
}
