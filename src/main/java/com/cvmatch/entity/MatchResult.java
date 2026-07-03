package com.cvmatch.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * =====================================================
 * ENTITY MATCH RESULT - Kết quả match CV với Job
 * =====================================================
 *
 * 【MỤC ĐÍCH】
 * Lưu kết quả phân tích AI: mức độ phù hợp giữa 1 CV và 1 Job.
 * Đây là BẢNG TRUNG GIAN (junction/association table) mở rộng
 * của quan hệ Many-to-Many giữa CvFile và Job.
 *
 * 【TẠI SAO KHÔNG DÙNG @ManyToMany TRỰC TIẾP?】
 * @ManyToMany chỉ tạo bảng trung gian với 2 cột FK (cv_file_id, job_id).
 * Nhưng ta cần lưu THÊM thông tin: score, analysis, strengths, weaknesses.
 * → Tạo Entity riêng với các field bổ sung.
 *
 * Đây là pattern phổ biến trong thực tế:
 *   Thay vì: CvFile @ManyToMany Job
 *   Ta dùng: CvFile @OneToMany MatchResult @ManyToOne Job
 *
 *   CvFile (1) ←──── (N) MatchResult (N) ────→ (1) Job
 *
 * 【@Table uniqueConstraints】
 * Đảm bảo 1 cặp (cv_file, job) chỉ có TỐI ĐA 1 kết quả match.
 * → Nếu insert trùng cặp → DB ném ConstraintViolationException.
 * → Tránh AI phân tích trùng lặp cho cùng một cặp CV-Job.
 *
 * 【BigDecimal CHO SCORE】
 * Tại sao dùng BigDecimal thay vì Double?
 *
 * Double có lỗi floating-point:
 *   0.1 + 0.2 = 0.30000000000000004 (không phải 0.3!)
 *   85.50 có thể thành 85.4999999...
 *
 * BigDecimal: chính xác tuyệt đối
 *   new BigDecimal("85.50") luôn là 85.50
 *
 * Quy tắc:
 * - Tiền tệ, điểm số, tỷ lệ → BigDecimal
 * - Tính toán khoa học, đồ họa → Double (cần tốc độ, chấp nhận sai số nhỏ)
 *
 * 【@Column(precision, scale)】
 * precision = tổng số chữ số (cả trước và sau dấu chấm)
 * scale = số chữ số sau dấu chấm
 *
 * precision=5, scale=2 → DECIMAL(5,2):
 *   → Giá trị tối đa: 999.99
 *   → Giá trị tối thiểu: -999.99
 *   → Phù hợp cho score từ 0.00 đến 100.00
 *
 * Ví dụ:
 *   precision=10, scale=2 → 99999999.99 (phù hợp cho tiền VND)
 *   precision=5, scale=4  → 9.9999 (phù hợp cho tỷ lệ/percentage)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
    name = "match_results",
    uniqueConstraints = {
        /**
         * 【@UniqueConstraint】
         * Composite Unique Constraint: kết hợp 2 cột tạo thành unique.
         * → Cùng 1 CV match với cùng 1 Job → chỉ có 1 record.
         * → CV A match Job 1 và CV A match Job 2 → OK (khác job).
         * → CV A match Job 1 và CV B match Job 1 → OK (khác CV).
         * → CV A match Job 1 và CV A match Job 1 → LỖI (trùng cặp).
         *
         * Khác với @Column(unique=true): chỉ unique 1 cột riêng lẻ.
         */
        @UniqueConstraint(
            name = "uk_match_cv_job",
            columnNames = {"cv_file_id", "job_id"}
        )
    }
)
public class MatchResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * CV được phân tích.
     * Quan hệ N-1: Nhiều MatchResult cho 1 CvFile.
     *
     * 【@JoinColumn(name = "cv_file_id")】
     * Tên cột FK trong bảng match_results.
     * nullable = false: Mỗi MatchResult BẮT BUỘC phải gắn với 1 CvFile.
     */
    @ManyToOne
    @JoinColumn(name = "cv_file_id", nullable = false)
    private CvFile cvFile;

    /**
     * Job được so sánh.
     * Quan hệ N-1: Nhiều MatchResult cho 1 Job.
     */
    @ManyToOne
    @JoinColumn(name = "job_id", nullable = false)
    private Job job;

    /**
     * Điểm phù hợp do AI đánh giá (0.00 - 100.00).
     *
     * DECIMAL(5,2) trong DB:
     *   - 5 chữ số tổng, 2 chữ số sau dấu chấm
     *   - Range: 0.00 → 999.99 (nhưng logic chỉ cho phép 0-100)
     *
     * BigDecimal trong Java:
     *   - Chính xác tuyệt đối (không có floating-point error)
     *   - So sánh: score.compareTo(new BigDecimal("80")) >= 0
     *   - KHÔNG dùng == để so sánh BigDecimal!
     *     new BigDecimal("80.0").equals(new BigDecimal("80.00")) → FALSE!
     *     new BigDecimal("80.0").compareTo(new BigDecimal("80.00")) → 0 (bằng nhau)
     */
    @Column(precision = 5, scale = 2)
    private BigDecimal score;

    /**
     * Phân tích tổng quan từ AI.
     * TEXT type vì phân tích có thể dài nhiều đoạn.
     *
     * VD: "Ứng viên có 5 năm kinh nghiệm Java, phù hợp 85% với yêu cầu.
     *      Mạnh về backend development, cần bổ sung kiến thức DevOps..."
     */
    @Column(columnDefinition = "TEXT")
    private String analysis;

    /**
     * Điểm mạnh của ứng viên so với yêu cầu.
     * VD: "Java Expert, Spring Boot proficient, AWS certified"
     */
    @Column(columnDefinition = "TEXT")
    private String strengths;

    /**
     * Điểm yếu / khoảng trống so với yêu cầu.
     * VD: "No Kubernetes experience, limited frontend skills"
     */
    @Column(columnDefinition = "TEXT")
    private String weaknesses;

    /**
     * Thời điểm thực hiện phân tích match.
     */
    @Column(nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
