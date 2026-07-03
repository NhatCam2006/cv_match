package com.cvmatch.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;

/**
 * =====================================================
 * DTO - DASHBOARD STATS RESPONSE (Thống kê tổng quan hệ thống)
 * =====================================================
 *
 * 【MỤC ĐÍCH】
 * Cung cấp dữ liệu thống kê cho trang Dashboard (trang chủ admin).
 * Admin nhìn vào Dashboard để biết tình trạng hệ thống nhanh chóng.
 *
 * 【AGGREGATE DATA】
 * DTO này tổng hợp dữ liệu từ NHIỀU repository:
 *   - totalCvs      ← cvFileRepository.count()
 *   - totalJobs      ← jobRepository.count()
 *   - totalMatches   ← matchResultRepository.count()
 *   - processedCvs   ← cvFileRepository.countByStatus(PROCESSED)
 *   - pendingCvs     ← cvFileRepository.countByStatus(PENDING)
 *   - averageScore   ← matchResultRepository tính trung bình
 *
 * → 1 API call = 1 object chứa tất cả thống kê
 * → Client không cần gọi 6 API riêng lẻ!
 *
 * 【PRIMITIVE vs WRAPPER TYPE】
 * - long (primitive): không thể null, mặc định = 0
 *   → Dùng cho count (số lượng luôn >= 0, không bao giờ null)
 *
 * - Double (wrapper): có thể null
 *   → Dùng cho averageScore vì nếu chưa có match nào,
 *     trung bình = null (không phải 0.0)
 *
 * 【CÂU HỎI PHỎNG VẤN】
 * Q: Khi nào dùng primitive (int, long) vs wrapper (Integer, Long)?
 * A: - Primitive: khi giá trị LUÔN có (count, flag), performance tốt hơn
 *    - Wrapper: khi giá trị CÓ THỂ null (DB column nullable), dùng trong Collection
 *    - JPA Entity @Id: nên dùng Wrapper (Long) vì id = null khi chưa persist
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardStatsResponse {

    /**
     * Tổng số CV đã upload vào hệ thống.
     * Bao gồm tất cả trạng thái: PENDING + PROCESSED + FAILED.
     */
    private long totalCvs;

    /**
     * Tổng số tin tuyển dụng (cả ACTIVE và CLOSED).
     */
    private long totalJobs;

    /**
     * Tổng số lượt match CV-Job đã thực hiện.
     */
    private long totalMatches;

    /**
     * Số CV đã xử lý thành công (status = PROCESSED).
     */
    private long processedCvs;

    /**
     * Số CV đang chờ xử lý (status = PENDING).
     * Nếu con số này lớn → hệ thống đang bị tắc nghẽn.
     */
    private long pendingCvs;

    /**
     * Điểm match trung bình trên toàn hệ thống.
     * Null nếu chưa có kết quả match nào.
     */
    private BigDecimal averageScore;
}
