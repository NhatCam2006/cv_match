package com.cvmatch.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * =====================================================
 * DTO - JOB CREATE REQUEST (Yêu cầu tạo tin tuyển dụng)
 * =====================================================
 *
 * 【THIẾT KẾ DTO CHO CREATE vs UPDATE】
 * Tại sao tách riêng JobCreateRequest và JobUpdateRequest?
 *
 * 1. Create: TẤT CẢ field là bắt buộc (@NotBlank)
 *    → Khi tạo job mới, phải có đầy đủ thông tin.
 *
 * 2. Update: TẤT CẢ field là tùy chọn (nullable)
 *    → Khi sửa, chỉ gửi field cần thay đổi (Partial Update).
 *
 * Nếu dùng chung 1 DTO, không phân biệt được field nào bắt buộc
 * khi create vs optional khi update.
 *
 * 【PATTERN THƯỜNG GẶP】
 * Trong thực tế, có nhiều cách thiết kế:
 * - Cách 1: Tách riêng CreateDTO và UpdateDTO (như project này) → Rõ ràng nhất
 * - Cách 2: Dùng validation groups → 1 DTO, validate khác nhau theo group
 * - Cách 3: Dùng JsonPatch / JsonMergePatch → Chuẩn REST nhất nhưng phức tạp
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobCreateRequest {

    /**
     * Tiêu đề tin tuyển dụng.
     * Ví dụ: "Senior Java Developer", "Frontend React Engineer"
     */
    @NotBlank(message = "Tiêu đề không được để trống")
    private String title;

    /**
     * Mô tả chi tiết công việc.
     * Ví dụ: "Phát triển hệ thống microservices, làm việc với team 5 người..."
     */
    @NotBlank(message = "Mô tả công việc không được để trống")
    private String description;

    /**
     * Yêu cầu ứng viên.
     * Ví dụ: "3+ năm kinh nghiệm Java, Spring Boot, PostgreSQL, Docker..."
     * → AI sẽ dùng field này để match với nội dung CV.
     */
    @NotBlank(message = "Yêu cầu công việc không được để trống")
    private String requirements;
}
