package com.cvmatch.enums;

/**
 * =====================================================
 * ENUM JOB STATUS - Trạng thái tin tuyển dụng
 * =====================================================
 *
 * 【MỤC ĐÍCH】
 * Quản lý vòng đời (lifecycle) của một tin tuyển dụng.
 * Khi ADMIN tạo tin → ACTIVE (đang tuyển).
 * Khi hết hạn hoặc đã tuyển đủ → CLOSED (đã đóng).
 *
 * 【TẠI SAO CHỈ CÓ 2 TRẠNG THÁI?】
 * Đây là phiên bản đơn giản cho mục đích học tập.
 * Trong thực tế, có thể thêm: DRAFT, PAUSED, EXPIRED, ARCHIVED...
 *
 * 【SỬ DỤNG TRONG CODE】
 * - Entity Job: lưu trạng thái hiện tại
 * - Repository: tìm job theo trạng thái (findByStatus)
 * - API: filter danh sách job đang active
 *
 * Ví dụ:
 *   List<Job> activeJobs = jobRepository.findByStatus(JobStatus.ACTIVE);
 *
 * 【ENUM VÀ DATABASE】
 * Khi dùng @Enumerated(EnumType.STRING), JPA lưu "ACTIVE" hoặc "CLOSED"
 * vào cột VARCHAR trong DB → dễ đọc khi query trực tiếp DB.
 *
 * Nếu dùng @Enumerated(EnumType.ORDINAL), JPA lưu 0 hoặc 1
 * → nguy hiểm vì nếu thêm enum mới vào giữa, thứ tự bị thay đổi!
 */
public enum JobStatus {

    /**
     * ACTIVE: Tin tuyển dụng đang hoạt động.
     * - CV mới có thể được match với job này
     * - Hiển thị trong danh sách job công khai
     */
    ACTIVE,

    /**
     * CLOSED: Tin tuyển dụng đã đóng.
     * - Không nhận CV mới để match
     * - Vẫn giữ lại kết quả match cũ để xem lại
     * - Có thể mở lại (chuyển về ACTIVE) nếu cần
     */
    CLOSED
}
