package com.cvmatch.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * =====================================================
 * DTO - JOB UPDATE REQUEST (Yêu cầu cập nhật tin tuyển dụng)
 * =====================================================
 *
 * 【PARTIAL UPDATE PATTERN】
 * Tất cả field đều nullable (không có @NotBlank).
 * Client chỉ gửi field nào muốn thay đổi, field không gửi = null.
 *
 * Ví dụ: Chỉ muốn đổi tiêu đề:
 * {
 *   "title": "Senior Java Developer (Updated)"
 * }
 * → description và requirements = null → Service sẽ giữ nguyên giá trị cũ.
 *
 * 【XỬ LÝ TRONG SERVICE】
 * Trong Service, ta check null trước khi cập nhật:
 *
 *   if (request.getTitle() != null) {
 *       job.setTitle(request.getTitle());
 *   }
 *   if (request.getDescription() != null) {
 *       job.setDescription(request.getDescription());
 *   }
 *
 * 【PUT vs PATCH】
 * - PUT: Thay thế TOÀN BỘ resource → cần gửi đầy đủ tất cả field
 * - PATCH: Cập nhật MỘT PHẦN → chỉ gửi field cần thay đổi
 * → DTO này phù hợp với PATCH hơn, nhưng trong thực tế
 *   nhiều API dùng PUT với partial update (không strict REST).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobUpdateRequest {

    /**
     * Tiêu đề mới (nullable).
     * Nếu null → giữ nguyên tiêu đề cũ.
     */
    private String title;

    /**
     * Mô tả công việc mới (nullable).
     * Nếu null → giữ nguyên mô tả cũ.
     */
    private String description;

    /**
     * Yêu cầu ứng viên mới (nullable).
     * Nếu null → giữ nguyên yêu cầu cũ.
     */
    private String requirements;
}
