package vn.rikkei.jobmatch.ai;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

// AI-CHANGE: [JA1] Bộ nhớ đệm trong bộ nhớ cho kết quả AI matching, TTL 10 phút theo (cv.trim(), limit)
@Component
public class AiMatchCache {

    // AI-CHANGE: [JA1] Thời gian sống cố định 10 phút tính từ thời điểm lưu kết quả thành công
    static final Duration TTL = Duration.ofMinutes(10);

    // AI-CHANGE: [JA1] Khóa cache chuẩn hóa theo cv.trim() và limit; che nội dung CV trong toString() để không lộ qua log
    record CacheKey(String normalizedCv, int limit) {
        @Override
        public String toString() {
            return "CacheKey[limit=" + limit + ", cvLength=" + normalizedCv.length() + "]";
        }
    }

    private record CacheEntry(AiMatchResponse response, Instant expiresAt) {
        boolean isExpired(Instant now) {
            return !now.isBefore(expiresAt);
        }
    }

    private final ConcurrentHashMap<CacheKey, CacheEntry> entries = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<CacheKey, Object> keyLocks = new ConcurrentHashMap<>();
    private volatile Clock clock = Clock.systemUTC();

    // AI-CHANGE: [JA1] Tạo khóa cache từ cv đã trim và limit hiệu lực (sau khi áp dụng mặc định)
    public CacheKey keyOf(String cv, int limit) {
        String normalizedCv = cv == null ? "" : cv.trim();
        return new CacheKey(normalizedCv, limit);
    }

    // AI-CHANGE: [JA1] Lấy kết quả từ cache nếu còn hạn; tự động loại bỏ entry nếu đã hết hạn 10 phút
    public AiMatchResponse get(CacheKey key) {
        CacheEntry entry = entries.get(key);
        if (entry == null) {
            return null;
        }
        Instant now = clock.instant();
        if (entry.isExpired(now)) {
            entries.remove(key, entry);
            return null;
        }
        return entry.response();
    }

    // AI-CHANGE: [JA1] Lưu kết quả thành công vào cache với hạn 10 phút và dọn các entry hết hạn
    public void put(CacheKey key, AiMatchResponse response) {
        if (response == null) {
            return;
        }
        Instant now = clock.instant();
        evictExpired(now);
        entries.put(key, new CacheEntry(response, now.plus(TTL)));
    }

    // AI-CHANGE: [JA1] Khóa theo từng CacheKey để tránh nhiều request đồng thời cùng khóa gọi LLM trùng lặp
    public Object lockFor(CacheKey key) {
        return keyLocks.computeIfAbsent(key, k -> new Object());
    }

    private void evictExpired(Instant now) {
        entries.entrySet().removeIf(e -> e.getValue().isExpired(now));
    }

    // AI-CHANGE: [JA1] Hỗ trợ kiểm thử giả lập đồng hồ và xóa sạch cache giữa các test mà không cần Thread.sleep
    void setClock(Clock clock) {
        this.clock = clock == null ? Clock.systemUTC() : clock;
    }

    void clear() {
        entries.clear();
        keyLocks.clear();
    }
}
