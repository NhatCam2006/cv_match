package com.cvmatch.repository;

import com.cvmatch.entity.MatchResult;
import com.cvmatch.entity.Job;
import com.cvmatch.entity.CvFile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * =====================================================
 * REPOSITORY - MATCH RESULT REPOSITORY
 * =====================================================
 *
 * 【REPOSITORY NÀY DEMO NHIỀU KỸ THUẬT NÂNG CAO】
 * 1. Derived query với OrderBy
 * 2. Composite field query (CvFileId + JobId)
 * 3. @Query với JPQL (custom query)
 * 4. @Param cho named parameters
 * 5. Aggregate functions (AVG, COUNT)
 * 6. Phân trang
 *
 * 【DERIVED QUERY vs @Query - KHI NÀO DÙNG CÁI NÀO?】
 *
 * Dùng Derived Query khi:
 *   ✅ Query đơn giản: findByXxx, findByXxxAndYyy
 *   ✅ Tên method tự mô tả được logic
 *   ✅ Ít điều kiện (1-3 điều kiện)
 *
 * Dùng @Query khi:
 *   ✅ Query phức tạp: JOIN, GROUP BY, subquery
 *   ✅ Aggregate functions: AVG, SUM, COUNT, MAX, MIN
 *   ✅ Derived query name quá dài, khó đọc
 *   ✅ Cần tối ưu performance (custom query thay vì generated)
 *
 * Ví dụ derived query quá dài:
 *   findByJobIdAndScoreGreaterThanEqualOrderByScoreDesc(...)
 *   → Quá dài! Nên dùng @Query cho dễ đọc.
 */
@Repository
public interface MatchResultRepository extends JpaRepository<MatchResult, Long> {

    /**
     * 【DERIVED QUERY VỚI ORDER BY】
     *
     * findByJobIdOrderByScoreDesc:
     *   findBy → SELECT
     *   JobId → WHERE job_id = ?
     *   OrderBy → ORDER BY
     *   Score → score
     *   Desc → DESC (giảm dần)
     *
     * → SQL: SELECT * FROM match_results WHERE job_id = ? ORDER BY score DESC
     *
     * Mục đích: Xem kết quả match cho 1 job, sắp xếp từ cao → thấp.
     * → CV có điểm cao nhất hiển thị đầu tiên.
     *
     * Các keyword OrderBy:
     *   OrderByXxxAsc → sắp xếp tăng dần (mặc định nếu không ghi Asc/Desc)
     *   OrderByXxxDesc → sắp xếp giảm dần
     *   OrderByXxxAscYyyDesc → sort nhiều field
     */
    List<MatchResult> findByJobIdOrderByScoreDesc(Long jobId);

    /**
     * Tìm tất cả kết quả match cho 1 CV.
     * → Xem CV này phù hợp với những job nào.
     *
     * SQL: SELECT * FROM match_results WHERE cv_file_id = ?
     */
    List<MatchResult> findByCvFileId(Long cvFileId);

    /**
     * Tìm kết quả match cho 1 cặp CV-Job cụ thể.
     *
     * 【COMPOSITE FIELD QUERY】
     * findByCvFileIdAndJobId:
     *   CvFileId → WHERE cv_file_id = ?
     *   And → AND
     *   JobId → AND job_id = ?
     *
     * → SQL: SELECT * FROM match_results WHERE cv_file_id = ? AND job_id = ?
     *
     * Optional vì có thể chưa có kết quả match cho cặp này.
     * Dùng để kiểm tra trước khi tạo mới (tránh duplicate).
     *
     *   if (matchResultRepository.findByCvFileIdAndJobId(cvId, jobId).isPresent()) {
     *       throw new RuntimeException("Cặp CV-Job này đã được match rồi!");
     *   }
     */
    Optional<MatchResult> findByCvFileIdAndJobId(Long cvFileId, Long jobId);

    /**
     * 【@Query - CUSTOM JPQL QUERY】
     *
     * Khi derived query không đủ (cần aggregate function AVG),
     * ta viết JPQL (Java Persistence Query Language) trực tiếp.
     *
     * 【JPQL vs SQL】
     * JPQL query trên ENTITY (Java object), KHÔNG phải trên TABLE (DB).
     *
     *   JPQL: SELECT AVG(m.score) FROM MatchResult m WHERE m.job.id = :jobId
     *         ↑ MatchResult = Entity name     ↑ m.job.id = navigation qua @ManyToOne
     *
     *   SQL:  SELECT AVG(score) FROM match_results WHERE job_id = :jobId
     *         ↑ match_results = table name    ↑ job_id = column name
     *
     * Ưu điểm JPQL:
     * - Portable: chạy được trên mọi DB (MySQL, PostgreSQL, Oracle...)
     * - Type-safe hơn: dùng entity field name, IDE có thể check
     * - Navigation: m.job.id → tự JOIN nếu cần
     *
     * Nhược điểm JPQL:
     * - Không hỗ trợ hết SQL features (VD: window functions, CTE)
     * - Performance có thể kém hơn native SQL trong một số trường hợp
     *
     * 【@Param("jobId")】
     * Bind tham số vào JPQL query.
     * :jobId trong query → map với @Param("jobId") Long jobId
     *
     * Nếu không dùng @Param, Spring Data dùng thứ tự tham số:
     *   ?1 = tham số thứ 1, ?2 = tham số thứ 2
     *   → Dễ nhầm! Luôn dùng @Param cho rõ ràng.
     *
     * 【RETURN TYPE Double (wrapper)】
     * AVG() trả null nếu không có record nào → phải dùng Double (wrapper).
     * Nếu dùng double (primitive), null bị unbox → NullPointerException!
     */
    @Query("SELECT AVG(m.score) FROM MatchResult m WHERE m.job.id = :jobId")
    Double findAverageScoreByJobId(@Param("jobId") Long jobId);

    /**
     * 【@Query VỚI AGGREGATE COUNT + ĐIỀU KIỆN】
     *
     * Đếm số CV có điểm >= ngưỡng tối thiểu cho 1 job.
     * Ví dụ: Có bao nhiêu CV đạt >= 80 điểm cho job "Java Developer"?
     *
     * JPQL: SELECT COUNT(m) FROM MatchResult m
     *       WHERE m.job.id = :jobId AND m.score >= :minScore
     *
     * 【NAMED PARAMETER BINDING】
     * :jobId → @Param("jobId") Long jobId
     * :minScore → @Param("minScore") BigDecimal minScore
     *
     * Sử dụng:
     *   Long count = matchResultRepository
     *       .countByJobIdAndScoreGreaterThanEqual(jobId, new BigDecimal("80"));
     *   // → Có 5 CV đạt >= 80 điểm
     *
     * 【TẠI SAO DÙNG @Query THAY VÌ DERIVED QUERY?】
     * Derived query tương đương:
     *   Long countByJobIdAndScoreGreaterThanEqual(Long jobId, BigDecimal minScore)
     *   → Cũng hoạt động! Nhưng dùng @Query ở đây để demo cách viết JPQL.
     *
     * Trong thực tế:
     * - Nếu derived query ĐỌC ĐƯỢC → dùng derived query
     * - Nếu derived query QUÁ DÀI → dùng @Query
     */
    @Query("SELECT COUNT(m) FROM MatchResult m WHERE m.job.id = :jobId AND m.score >= :minScore")
    Long countByJobIdAndScoreGreaterThanEqual(
            @Param("jobId") Long jobId,
            @Param("minScore") BigDecimal minScore
    );

    /**
     * Tìm kết quả match theo job (có phân trang).
     *
     * Page<MatchResult> kết hợp với Pageable:
     *   → Tự động thêm LIMIT, OFFSET, và COUNT query
     *   → Trả về Page object chứa data + pagination info
     *
     * Sử dụng trong API:
     *   GET /api/match/job/1?page=0&size=10&sort=score,desc
     *   → Trang 0, 10 kết quả/trang, sort theo score giảm dần
     */
    Page<MatchResult> findByJobId(Long jobId, Pageable pageable);

    /**
     * Tìm kết quả match theo job, sắp xếp theo điểm giảm dần (có phân trang).
     */
    Page<MatchResult> findByJobOrderByScoreDesc(Job job, Pageable pageable);

    /**
     * Tìm danh sách kết quả match theo file CV.
     */
    List<MatchResult> findByCvFile(CvFile cvFile);

    /**
     * Tính điểm trung bình của tất cả kết quả match trong hệ thống.
     */
    @Query("SELECT AVG(m.score) FROM MatchResult m")
    BigDecimal findAverageScore();
}
