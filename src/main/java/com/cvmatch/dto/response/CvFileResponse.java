package com.cvmatch.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * =====================================================
 * DTO - CV FILE RESPONSE (Phản hồi thông tin file CV)
 * =====================================================
 *
 * 【TẠI SAO KHÔNG TRẢ VỀ FILE PATH?】
 * Entity CvFile có:
 *   - filePath: đường dẫn lưu file trên server (VD: "/uploads/cv/abc123.pdf")
 *   - fileName: tên file đã hash/rename (VD: "abc123.pdf")
 *
 * Nhưng DTO KHÔNG trả về filePath và fileName vì:
 * 1. Bảo mật: Client không cần biết cấu trúc thư mục server
 * 2. Tránh tấn công Path Traversal (hacker lợi dụng đường dẫn)
 * 3. Client chỉ cần biết tên gốc (originalName) để hiển thị
 *
 * Nếu client cần download file → gọi API download riêng:
 *   GET /api/cv/{id}/download → Server đọc file và trả về stream.
 *
 * 【FILE SIZE】
 * fileSize tính bằng bytes.
 * Client tự format: 1024 bytes → "1 KB", 1048576 bytes → "1 MB"
 * → Logic format thuộc về UI, server chỉ trả raw data.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CvFileResponse {

    private Long id;

    /**
     * Tên file đã rename trên server (UUID).
     */
    private String fileName;

    /**
     * Tên file CV gốc mà user upload (VD: "NguyenVanA_CV.pdf").
     */
    private String originalName;

    /**
     * Đường dẫn file trên server.
     */
    private String filePath;

    /**
     * Kích thước file tính bằng bytes.
     */
    private Long fileSize;

    /**
     * Trạng thái xử lý: "PENDING", "PROCESSED", "FAILED".
     */
    private String status;

    /**
     * Tên người upload.
     */
    private String uploadedByName;

    /**
     * Tiêu đề công việc ứng tuyển.
     */
    private String jobTitle;

    /**
     * ID công việc ứng tuyển.
     */
    private Long jobId;

    /**
     * Thời điểm upload file.
     */
    private LocalDateTime uploadedAt;
}
