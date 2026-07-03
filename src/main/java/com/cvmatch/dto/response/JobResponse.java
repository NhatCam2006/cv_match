package com.cvmatch.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * =====================================================
 * DTO - JOB RESPONSE (Phản hồi thông tin tin tuyển dụng)
 * =====================================================
 *
 * 【ENTITY → DTO MAPPING】
 * Entity Job có nhiều field phức tạp:
 *   - createdBy (User object) → chỉ cần trả tên, không trả cả object
 *   - matchResults (List) → không cần trả trong response job
 *   - status (Enum) → chuyển thành String cho client dễ xử lý
 *
 * DTO chỉ chứa đúng những gì client cần hiển thị:
 *   Entity Job.createdBy.fullName  →  DTO: createdByName (String)
 *   Entity Job.status (Enum)       →  DTO: status (String)
 *
 * 【CÁCH MAPPING TRONG SERVICE】
 * Có 3 cách phổ biến:
 *
 * 1. Manual mapping (project này dùng):
 *    JobResponse.builder()
 *        .id(job.getId())
 *        .title(job.getTitle())
 *        .createdByName(job.getCreatedBy().getFullName())
 *        .build();
 *    → Đơn giản, dễ hiểu, kiểm soát hoàn toàn.
 *
 * 2. ModelMapper / MapStruct (thư viện tự động map):
 *    modelMapper.map(job, JobResponse.class);
 *    → Nhanh khi Entity và DTO giống nhau, nhưng khó debug khi phức tạp.
 *
 * 3. Constructor/static method trong DTO:
 *    public static JobResponse fromEntity(Job job) { ... }
 *    → Gom logic mapping vào DTO, gọn Service.
 *
 * 【LocalDateTime】
 * Java 8+ date/time API (thay thế java.util.Date đã lỗi thời).
 * Jackson tự serialize thành ISO-8601: "2024-01-15T10:30:00"
 * → Client dễ parse bằng JavaScript: new Date(dateString)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobResponse {

    private Long id;

    private String title;

    private String description;

    private String requirements;

    /**
     * Trạng thái job dạng String: "ACTIVE" hoặc "CLOSED".
     * Dùng String thay vì Enum để DTO không phụ thuộc vào domain layer.
     */
    private String status;

    /**
     * Tên người tạo job (lấy từ User.fullName).
     * Thay vì trả cả User object (chứa password!), chỉ trả tên.
     */
    private String createdByName;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
