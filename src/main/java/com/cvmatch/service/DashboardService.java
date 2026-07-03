package com.cvmatch.service;

import com.cvmatch.dto.response.DashboardStatsResponse;
import com.cvmatch.enums.CvStatus;
import com.cvmatch.enums.JobStatus;
import com.cvmatch.repository.CvFileRepository;
import com.cvmatch.repository.JobRepository;
import com.cvmatch.repository.MatchResultRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Service tạo dữ liệu thống kê cho Admin Dashboard.
 *
 * ====================================================================
 * Dashboard Pattern — Tổng hợp dữ liệu từ nhiều nguồn
 * ====================================================================
 * → Dashboard hiển thị tổng quan toàn bộ hệ thống cho Admin.
 * → Cần gom dữ liệu từ NHIỀU bảng/repository:
 *   - CvFileRepository: tổng CV, CV đã xử lý, CV đang chờ
 *   - JobRepository: tổng jobs đang tuyển
 *   - MatchResultRepository: tổng matches, điểm trung bình
 *
 * → DashboardService là "aggregator" — tổng hợp dữ liệu.
 *
 * ====================================================================
 * Trong ứng dụng thực tế, Dashboard thường cần:
 * ====================================================================
 * 1. Caching: dữ liệu thống kê thay đổi chậm → cache kết quả
 *    → Dùng @Cacheable (Spring Cache) hoặc Redis
 *    → Ví dụ: @Cacheable(value = "dashboardStats", key = "'stats'")
 *
 * 2. Scheduled refresh: cập nhật cache theo lịch
 *    → @Scheduled(fixedRate = 60000) → cập nhật mỗi 60 giây
 *
 * 3. Separate read model: nếu data lớn, tạo bảng riêng cho thống kê
 *    → CQRS pattern (Command Query Responsibility Segregation)
 *
 * 4. Async aggregation: nếu query chậm, chạy background job
 *    → @Async + CompletableFuture
 *
 * Với project nhỏ như CV Match, query trực tiếp là đủ.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class DashboardService {

    private final CvFileRepository cvFileRepository;
    private final JobRepository jobRepository;
    private final MatchResultRepository matchResultRepository;

    /**
     * Lấy thống kê tổng quan cho Dashboard.
     *
     * ====================================================================
     * Aggregate Queries — Các truy vấn tổng hợp
     * ====================================================================
     * → count(): SELECT COUNT(*) FROM table
     * → countByStatus(): SELECT COUNT(*) FROM table WHERE status = ?
     *
     * Các method này cần khai báo trong Repository:
     *
     *   // CvFileRepository:
     *   long countByStatus(CvStatus status);
     *
     *   // JobRepository:
     *   long countByStatus(JobStatus status);
     *
     *   // MatchResultRepository:
     *   @Query("SELECT AVG(m.score) FROM MatchResult m")
     *   BigDecimal findAverageScore();
     *
     * Spring Data JPA tự tạo query từ tên method (derived query):
     *   countByStatus → SELECT COUNT(*) FROM ... WHERE status = ?
     *
     * Với query phức tạp (AVG), dùng @Query để viết JPQL thủ công.
     *
     * ====================================================================
     * JPQL vs Native SQL
     * ====================================================================
     * JPQL (Java Persistence Query Language):
     *   → Truy vấn trên ENTITY (không phải table).
     *   → @Query("SELECT AVG(m.score) FROM MatchResult m")
     *   → "MatchResult" là tên CLASS, "m.score" là tên FIELD.
     *   → Portable: chạy trên mọi database (PostgreSQL, MySQL, H2...).
     *
     * Native SQL:
     *   → Truy vấn trực tiếp trên TABLE.
     *   → @Query(value = "SELECT AVG(score) FROM match_results", nativeQuery = true)
     *   → Dùng khi cần tính năng riêng của DB (PostgreSQL-specific functions).
     *
     * @return DashboardStatsResponse — dữ liệu thống kê
     */
    public DashboardStatsResponse getStats() {
        log.info("Đang tính toán thống kê Dashboard...");

        // Đếm tổng số CV đã upload
        long totalCvs = cvFileRepository.count();

        // Đếm số jobs đang active (đang tuyển)
        long totalJobs = jobRepository.countByStatus(JobStatus.ACTIVE);

        // Đếm tổng số kết quả matching
        long totalMatches = matchResultRepository.count();

        // Đếm CV theo trạng thái
        long processedCvs = cvFileRepository.countByStatus(CvStatus.PROCESSED);
        long pendingCvs = cvFileRepository.countByStatus(CvStatus.PENDING);

        /*
         * Tính điểm trung bình của tất cả kết quả matching.
         *
         * findAverageScore() trả về BigDecimal (có thể null nếu chưa có data).
         * → Nếu null → mặc định 0.
         *
         * BigDecimal.setScale(2, RoundingMode.HALF_UP):
         * → Làm tròn 2 chữ số thập phân, quy tắc "half up" (5 trở lên làm tròn lên).
         * → Ví dụ: 85.456 → 85.46
         *
         * Tại sao dùng BigDecimal thay vì double?
         * → double có lỗi floating-point: 0.1 + 0.2 = 0.30000000000000004
         * → BigDecimal chính xác tuyệt đối → phù hợp cho tính toán tài chính, điểm số.
         *
         * Câu hỏi phỏng vấn:
         * Q: Tại sao không dùng float/double cho tiền tệ?
         * A: Float/double có lỗi floating-point precision.
         *    BigDecimal đảm bảo chính xác → dùng cho tiền, điểm số, phần trăm.
         */
        BigDecimal averageScore = matchResultRepository.findAverageScore();
        if (averageScore == null) {
            averageScore = BigDecimal.ZERO;
        } else {
            averageScore = averageScore.setScale(2, RoundingMode.HALF_UP);
        }

        log.info("Dashboard stats — CVs: {}, Jobs: {}, Matches: {}, Avg Score: {}",
                totalCvs, totalJobs, totalMatches, averageScore);

        // Xây dựng response DTO bằng Builder pattern
        return DashboardStatsResponse.builder()
                .totalCvs(totalCvs)
                .totalJobs(totalJobs)
                .totalMatches(totalMatches)
                .processedCvs(processedCvs)
                .pendingCvs(pendingCvs)
                .averageScore(averageScore)
                .build();
    }
}
