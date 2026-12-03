# Bài làm Applied AI

Họ tên: Hồ Khánh Linh
Mã sinh viên: PTIT_HN_187
Lớp: CNTT3 

Repository:
Công cụ AI đã dùng (ví dụ ChatGPT, Gemini, Claude, Copilot):

## 1. Nhật ký dùng AI (Mục 4.4 – tối thiểu 5 dòng, mỗi dòng đủ 4 cột)

| # | Bạn hỏi / giao việc gì cho AI | AI trả lời / sinh ra gì (tóm tắt) | Bạn giữ, sửa hay bỏ – vì sao | Bạn kiểm chứng bằng cách nào (lệnh, test, kết quả) |
|---|---|---|---|---|
| 1 | Kiểm tra toàn bộ dự án, môi trường, mã nguồn, build và test ban đầu | Liệt kê trạng thái Java/Gradle, cấu trúc gói, lỗi B1-B3 và phần còn thiếu | Giữ báo cáo đối chiếu theo PDF đề bài để làm từng bước | Chạy `./gradlew test` (2/2 PASS) và `./gradlew bootJar` thành công |
| 2 | Tìm nguyên nhân và sửa lỗi B1 (`GET /api/jobs?skill=...` không khớp chuỗi con, phân biệt hoa thường) | Đề xuất sửa `JobRepository.search` từ `j.skills = :skill` sang `lower(j.skills) like lower(concat('%', :skill, '%'))` | Giữ sửa tối thiểu tại `JobRepository.java`, không động B2/B3 | Viết `JobSkillSearchTest` (6 test case) và chạy `./gradlew test` |
| 3 | Tìm nguyên nhân và sửa lỗi B2 (`GET /api/jobs` trả cả tin `CLOSED`) | Bổ sung `j.status = 'OPEN'` trong `JobRepository.search`, giữ `findById` cho `GET /api/jobs/{id}` | Giữ sửa tối thiểu tại `JobRepository.java`, cập nhật kỳ vọng test `withoutSkillDoesNotFilterBySkill` và thêm test B2 không hardcode số lượng | Chạy `JobSkillSearchTest`, `JobOpenListingTest` và `TuKiemTraTest` qua `./gradlew test` |
| 4 | Tìm nguyên nhân và sửa lỗi B3 (`POST /api/jobs/{id}/applications` vẫn nộp được vào tin `CLOSED`) | Đề xuất kiểm tra `!"OPEN".equals(job.getStatus())` ngay sau khi tìm `Job` và ném `BusinessException(CONFLICT, "JOB_CLOSED", ...)` | Giữ sửa tối thiểu tại `ApplicationService.apply`, giữ nguyên validate email, chuẩn hóa email và kiểm tra trùng đơn | Viết `JobApplicationApplyTest` (6 test case) và chạy `./gradlew test` |
| 5 | Triển khai tính năng F1 (`PATCH /api/applications/{id}/status`) với kiểm tra trạng thái, chuyển trạng thái hợp lệ và tự đóng tin khi `HIRED` | Tạo `UpdateApplicationStatusRequest` (`@NotBlank`, `@Pattern`), thêm `updateStatus` dùng bảng `ALLOWED_TRANSITIONS` trong `ApplicationService` (`@Transactional`) và `@PatchMapping` ở `ApplicationController` | Giữ thiết kế đúng phân tầng, dùng chung transaction để cập nhật `JobApplication` và `Job`, tái sử dụng `ApplicationResponse`, `BusinessException` và `GlobalExceptionHandler` | Viết `ApplicationStatusUpdateTest` (7 test case) và chạy `./gradlew test` (26/26 PASS) |
| 6 | Triển khai tính năng F2 (`GET /api/jobs/{id}/applications?status=`) | Tận dụng `findByJobIdOrderByAppliedAtAscIdAsc`, bổ sung `findByJobIdAndStatusOrderByAppliedAtAscIdAsc`, thêm `listByJob` trong `ApplicationService` và `@GetMapping` ở `ApplicationController` | Giữ đúng phân tầng, validate `status` bằng `BadRequestException` (`400 BAD_REQUEST`) và kiểm tra `Job` tồn tại bằng `ResourceNotFoundException` (`404 NOT_FOUND`) | Viết `JobApplicationsListTest` (7 test case) và chạy `./gradlew test` (33/33 PASS) |
| 7 | Triển khai tính năng F3 (`GET /api/jobs/stats`) | Tạo `JobStatsResponse`, bổ sung 2 query tổng hợp `countOpenJobsByLevel` (`JobRepository`) và `countApplicationsByJobLevel` (`ApplicationRepository`), xử lý đủ 4 cấp độ theo thứ tự trong `JobService.getStats` và `@GetMapping("/stats")` ở `JobController` | Giữ đúng phân tầng, không hardcode số liệu, luôn trả đủ 4 cấp độ `INTERN, FRESHER, JUNIOR, MIDDLE` kể cả khi không có dữ liệu (`0`) | Viết `JobStatsTest` (3 test case dùng dữ liệu kiểm soát và động) và chạy `./gradlew test` (36/36 PASS) |
| 8 | Kiểm tra và triển khai cấu hình LLM (`llm.base-url`, `llm.api-key`, `llm.model`, `llm.timeout-seconds`) | Tái sử dụng khai báo sẵn trong `application.properties`, tạo `LlmProperties` (`@ConfigurationProperties(prefix = "llm")`) che `apiKey` trong `toString()` và `LlmConfig` (`@EnableConfigurationProperties`) | Giữ mặc định timeout 20 giây, không ghi/log/lộ API key, cho phép app khởi động bình thường khi chưa đặt `LLM_API_KEY` | Viết `LlmConfigTest` (4 test case dùng env giả lập, không gọi LLM thật), kiểm tra không có key thật trong mã và chạy `./gradlew test` (40/40 PASS) |

## 2. Lỗi đã sửa (Mục 4.1)

| Lỗi | Nguyên nhân (tệp, dòng) | Cách sửa | Test chứng minh |
|---|---|---|---|
| B1 | `src/main/java/vn/rikkei/jobmatch/job/JobRepository.java` dòng 13–14 dùng `j.skills = :skill` (so sánh bằng tuyệt đối và phân biệt hoa thường) | Đổi sang `lower(j.skills) like lower(concat('%', :skill, '%'))` trong `JobRepository.search` | `JobSkillSearchTest` (6/6 PASS) và `TuKiemTraTest` (2/2 PASS) qua `./gradlew test` |
| B2 | `src/main/java/vn/rikkei/jobmatch/job/JobRepository.java` dòng 13–15 truy vấn `search` thiếu điều kiện `j.status = 'OPEN'` nên trả cả tin `CLOSED` | Bổ sung `j.status = 'OPEN'` vào mệnh đề `where` của `JobRepository.search`; giữ nguyên `GET /api/jobs/{id}` | `JobOpenListingTest` (5/5 PASS), `JobSkillSearchTest` (6/6 PASS), `TuKiemTraTest` (2/2 PASS) qua `./gradlew test` |
| B3 | `src/main/java/vn/rikkei/jobmatch/application/ApplicationService.java` dòng 24–37 không kiểm tra `job.getStatus()` nên cho phép nộp hồ sơ vào tin `CLOSED` | Kiểm tra `!"OPEN".equals(job.getStatus())` ngay sau khi tìm thấy `Job` và ném `BusinessException(HttpStatus.CONFLICT, "JOB_CLOSED", ...)` | `JobApplicationApplyTest` (6/6 PASS) và toàn bộ test qua `./gradlew test` |

## 3. Tính năng mới tầng Fresher (Mục 4.2)

### F1 – Cập nhật trạng thái hồ sơ (`PATCH /api/applications/{id}/status`)
- **Triển khai:**
  - `UpdateApplicationStatusRequest`: validate `status` bằng `@NotBlank` và `@Pattern(regexp = "SUBMITTED|REVIEWING|REJECTED|HIRED")` (sai trả `400 VALIDATION_FAILED`).
  - `ApplicationService.updateStatus` (`@Transactional`): kiểm tra tồn tại hồ sơ (`404 NOT_FOUND`), kiểm tra chuyển đổi qua `ALLOWED_TRANSITIONS` (`SUBMITTED→REVIEWING|REJECTED`, `REVIEWING→REJECTED|HIRED`; bước khác ném `BusinessException` `409 INVALID_TRANSITION`), cập nhật `JobApplication.status` và tự động chuyển `Job.status = "CLOSED"` trong cùng transaction nếu trạng thái mới là `HIRED`.
  - `ApplicationController`: bổ sung `@PatchMapping("/api/applications/{id}/status")` trả `200 OK` cùng `ApplicationResponse`.
- **Kiểm thử thực tế:** `ApplicationStatusUpdateTest` (7/7 PASS) và toàn bộ 26/26 test PASS qua `./gradlew test`.

### F2 – Danh sách hồ sơ của một tin (`GET /api/jobs/{id}/applications?status=`)
- **File sửa:** `ApplicationRepository.java`, `ApplicationService.java`, `ApplicationController.java`.
- **Nguyên nhân/Hiện trạng:** `ApplicationRepository` đã có sẵn `findByJobIdOrderByAppliedAtAscIdAsc`, nhưng chưa có phương thức lọc theo `status`, chưa có hàm `listByJob` ở service và chưa có endpoint `@GetMapping("/api/jobs/{id}/applications")`.
- **Cách xử lý:**
  - `ApplicationRepository`: giữ nguyên `findByJobIdOrderByAppliedAtAscIdAsc` và bổ sung `findByJobIdAndStatusOrderByAppliedAtAscIdAsc(Long jobId, String status)`.
  - `ApplicationService.listByJob` (`@Transactional(readOnly = true)`): chuẩn hóa `status` (nếu rỗng/không truyền coi là `null`; nếu khác `SUBMITTED`, `REVIEWING`, `REJECTED`, `HIRED` ném `BadRequestException` → `400 BAD_REQUEST`); kiểm tra `Job` tồn tại (`404 NOT_FOUND`); gọi truy vấn tương ứng và map sang `List<ApplicationResponse>` (trả `[]` nếu chưa có hồ sơ phù hợp).
  - `ApplicationController`: bổ sung `@GetMapping("/api/jobs/{id}/applications")`.
- **Kiểm thử thực tế:** `JobApplicationsListTest` (7/7 PASS) và toàn bộ 33/33 test PASS qua `./gradlew test`.

### F3 – Thống kê theo cấp độ (`GET /api/jobs/stats`)
- **File tạo/sửa:** `JobStatsResponse.java` (mới), `JobRepository.java`, `ApplicationRepository.java`, `JobService.java`, `JobController.java`.
- **Cách triển khai:**
  - `JobRepository.countOpenJobsByLevel()`: đếm số tin `status = 'OPEN'` theo từng `level`.
  - `ApplicationRepository.countApplicationsByJobLevel()`: đếm tổng số hồ sơ (mọi trạng thái hồ sơ, mọi trạng thái tin `OPEN`/`CLOSED`) theo `a.job.level`.
  - `JobService.getStats()` (`@Transactional(readOnly = true)`): ánh xạ hai kết quả thống kê và luôn trả đủ 4 cấp độ đúng thứ tự `INTERN`, `FRESHER`, `JUNIOR`, `MIDDLE` (mặc định `0` nếu không có dữ liệu).
  - `JobController.getStats()`: thêm `@GetMapping("/stats")` trả `JobStatsResponse`.
- **Kiểm thử thực tế:** `JobStatsTest` (3/3 PASS) và toàn bộ 36/36 test PASS qua `./gradlew test`.

## 4. Tính năng AI POST /api/ai/match (Mục 4.3)

### Cấu hình LLM đã triển khai
- **Ánh xạ biến môi trường trong `application.properties`:**
  - `LLM_BASE_URL` → `llm.base-url` (mặc định `https://generativelanguage.googleapis.com/v1beta/openai`; hỗ trợ đổi sang Groq `https://api.groq.com/openai/v1` hoặc API tương thích OpenAI Chat Completions khác).
  - `LLM_API_KEY` → `llm.api-key` (không có giá trị mặc định thật, rỗng nếu chưa thiết lập).
  - `LLM_MODEL` → `llm.model` (mặc định `gemini-2.5-flash`; hỗ trợ đổi sang `llama-3.3-70b-versatile`, v.v.).
  - `LLM_TIMEOUT_SECONDS` → `llm.timeout-seconds` (mặc định `20` giây).
- **Lớp cấu hình:** `LlmProperties` (`@ConfigurationProperties(prefix = "llm")`) và `LlmConfig` (`@EnableConfigurationProperties(LlmProperties.class)`) trong gói `vn.rikkei.jobmatch.ai`.
- **Bảo vệ API key:** Không hardcode khóa trong mã nguồn/cấu hình/`bai_lam.md`; `LlmProperties.toString()` che `apiKey` thành `***` hoặc `<empty>` để tránh lộ qua log/exception; ứng dụng và các test không gọi LLM vẫn chạy khi chưa có `LLM_API_KEY`.
- **Kiểm thử thực tế:** `LlmConfigTest` (4/4 PASS, không gọi LLM thật) và toàn bộ 40/40 test PASS qua `./gradlew test`.

### Prompt hệ thống bạn dùng (dán nguyên văn)

### Bạn xử lý thế nào khi mô hình trả sai định dạng, bịa dữ liệu, hoặc dịch vụ lỗi

### Một lần AI (trợ lý lập trình) gợi ý sai và bạn phát hiện ra
