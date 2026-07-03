package com.cvmatch.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * =====================================================
 * DTO - MATCH RESULT RESPONSE (Phản hồi kết quả match CV-Job)
 * =====================================================
 *
 * 【MỤC ĐÍCH】
 * Hiển thị kết quả sau khi AI phân tích mức độ phù hợp giữa CV và Job.
 * Đây là output chính của hệ thống CV Match.
 *
 * 【DENORMALIZATION TRONG DTO】
 * DTO này "phẳng hóa" (flatten) dữ liệu từ nhiều Entity:
 *
 *   MatchResult Entity          MatchResultResponse DTO
 *   ┌─────────────────┐         ┌─────────────────────┐
 *   │ id               │   →    │ id                   │
 *   │ cvFile (Object)  │   →    │ cvFileId (Long)      │
 *   │                  │   →    │ cvOriginalName (Str) │
 *   │ job (Object)     │   →    │ jobId (Long)         │
 *   │                  │   →    │ jobTitle (String)    │
 *   │ score            │   →    │ score                │
 *   │ analysis         │   →    │ analysis             │
 *   └─────────────────┘         └─────────────────────┘
 *
 * Thay vì trả nested object (JSON lồng nhau), ta "phẳng" ra:
 * - cvFile → cvFileId + cvOriginalName
 * - job → jobId + jobTitle
 * → Client không cần navigate nested object, lấy data trực tiếp.
 *
 * 【BigDecimal vs Double cho SCORE】
 * BigDecimal: chính xác tuyệt đối, dùng cho tiền tệ và điểm số.
 * Double: có sai số floating-point (0.1 + 0.2 = 0.30000000000000004)
 * → Score 85.50 PHẢI là 85.50, không được là 85.4999999...
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MatchResultResponse {

    private Long id;

    // === Thông tin CV (flatten từ CvFile entity) ===

    private Long cvFileId;

    /**
     * Tên file CV đã rename trên server (thường là UUID + extension).
     */
    private String cvFileName;

    /**
     * Tên file CV gốc (VD: "NguyenVanA_CV.pdf").
     * Lấy từ CvFile.originalName.
     */
    private String cvOriginalName;

    // === Thông tin Job (flatten từ Job entity) ===

    private Long jobId;

    /**
     * Tiêu đề job (VD: "Senior Java Developer").
     * Lấy từ Job.title.
     */
    private String jobTitle;

    // === Thông tin Ứng viên ===
    private String candidateName;

    // === Kết quả phân tích từ AI ===

    /**
     * Điểm phù hợp (0.00 - 100.00).
     * BigDecimal đảm bảo chính xác khi hiển thị và so sánh.
     */
    private BigDecimal score;

    /**
     * Phân tích tổng quan từ AI.
     * VD: "Ứng viên có kinh nghiệm Java phù hợp, nhưng thiếu kinh nghiệm Docker."
     */
    private String analysis;

    /**
     * Điểm mạnh của ứng viên so với yêu cầu job.
     * VD: "5 năm kinh nghiệm Java, có chứng chỉ AWS, kỹ năng teamwork tốt."
     */
    private String strengths;

    /**
     * Điểm yếu / thiếu sót so với yêu cầu job.
     * VD: "Chưa có kinh nghiệm Kubernetes, chưa làm microservices."
     */
    private String weaknesses;

    /**
     * Thời điểm thực hiện phân tích match.
     */
    private LocalDateTime createdAt;
}
