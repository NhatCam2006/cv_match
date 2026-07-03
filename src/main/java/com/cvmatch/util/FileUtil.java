package com.cvmatch.util;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/**
 * Utility class xử lý file upload: lưu file, xóa file, validate file.
 *
 * ====================================================================
 * @Component là gì?
 * ====================================================================
 * → Đánh dấu class là Spring Bean — Spring tự tạo instance và quản lý.
 * → Là annotation "gốc" — @Service, @Repository, @Controller đều kế thừa từ @Component.
 *
 * Khi nào dùng @Component?
 * → Khi class KHÔNG thuộc rõ ràng vào tầng nào (service, repository, controller).
 * → FileUtil là utility class → dùng @Component là hợp lý.
 *
 * ====================================================================
 * @Value — Inject giá trị từ application.yml
 * ====================================================================
 * → Đọc property từ file cấu hình và gán vào field.
 * → Cú pháp: @Value("${property.name}")
 *
 * Ví dụ: application.yml có:
 *   app:
 *     upload:
 *       dir: ./uploads/cv
 *
 * → @Value("${app.upload.dir}") String uploadDir = "./uploads/cv"
 *
 * Các cách dùng @Value:
 *   @Value("${app.name}")             → lấy giá trị từ config
 *   @Value("${app.name:default}")     → có giá trị mặc định nếu không tìm thấy
 *   @Value("#{2 + 3}")                → SpEL expression (Spring Expression Language)
 *
 * Câu hỏi phỏng vấn:
 * Q: @Value khác @ConfigurationProperties như thế nào?
 * A: @Value: inject TỪNG giá trị riêng lẻ.
 *    @ConfigurationProperties: inject CẢ NHÓM giá trị vào 1 class (type-safe, nên dùng).
 *    Ví dụ: @ConfigurationProperties(prefix = "app.upload") → tự bind tất cả field.
 */
@Component
@Slf4j
public class FileUtil {

    /**
     * Đường dẫn thư mục upload — đọc từ application.yml.
     * → app.upload.dir = ./uploads/cv
     */
    @Value("${app.upload.dir}")
    private String uploadDir;

    /**
     * ====================================================================
     * @PostConstruct — Chạy SAU KHI bean được tạo xong
     * ====================================================================
     * → Spring lifecycle: Constructor → Inject dependencies → @PostConstruct
     * → Method này chạy 1 lần duy nhất khi ứng dụng khởi động.
     * → Thích hợp cho: khởi tạo tài nguyên, tạo thư mục, load cache, v.v.
     *
     * Thứ tự lifecycle đầy đủ của 1 Spring Bean:
     *   1. Constructor được gọi (new FileUtil())
     *   2. Dependencies được inject (@Value, @Autowired)
     *   3. @PostConstruct method chạy      ← ĐANG Ở ĐÂY
     *   4. Bean sẵn sàng sử dụng
     *   ...
     *   5. @PreDestroy method chạy (khi shutdown)
     *   6. Bean bị hủy
     *
     * Câu hỏi phỏng vấn:
     * Q: Tại sao không đặt code init vào constructor?
     * A: Trong constructor, @Value CHƯA ĐƯỢC inject!
     *    → uploadDir = null trong constructor.
     *    → @PostConstruct chạy SAU khi inject → uploadDir đã có giá trị.
     */
    @PostConstruct
    public void init() {
        try {
            Path uploadPath = Paths.get(uploadDir);
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
                log.info("Đã tạo thư mục upload: {}", uploadPath.toAbsolutePath());
            } else {
                log.info("Thư mục upload đã tồn tại: {}", uploadPath.toAbsolutePath());
            }
        } catch (IOException e) {
            log.error("Không thể tạo thư mục upload: {}", e.getMessage());
            throw new RuntimeException("Không thể tạo thư mục upload: " + uploadDir, e);
        }
    }

    /**
     * Lưu file upload vào ổ đĩa.
     *
     * ====================================================================
     * MultipartFile — Đại diện cho file upload từ HTTP request
     * ====================================================================
     * → MultipartFile là interface Spring cung cấp để xử lý file upload.
     * → Chứa thông tin: tên file, content type, size, data (bytes).
     *
     * Method quan trọng của MultipartFile:
     *   getOriginalFilename() → tên file gốc (cv_nguyenvan.pdf)
     *   getContentType()      → MIME type (application/pdf)
     *   getSize()             → kích thước (bytes)
     *   getInputStream()      → luồng đọc dữ liệu
     *   transferTo(File)      → lưu file vào đĩa
     *   isEmpty()             → file có rỗng không
     *
     * ====================================================================
     * UUID Filename — Tránh trùng tên file
     * ====================================================================
     * → Nếu 2 người upload file cùng tên "cv.pdf" → file sau ghi đè file trước!
     * → Giải pháp: tạo tên file duy nhất bằng UUID.
     *   UUID = Universally Unique Identifier (128-bit, gần như không trùng)
     *   Ví dụ: "a1b2c3d4-e5f6-7890-abcd-ef1234567890.pdf"
     *
     * @param file MultipartFile từ HTTP request
     * @return Đường dẫn file đã lưu (relative path)
     * @throws RuntimeException nếu không thể lưu file
     */
    public String saveFile(MultipartFile file) {
        // Bước 1: Validate file trước khi lưu
        validatePdfFile(file);

        try {
            // Bước 2: Lấy extension (.pdf) từ tên file gốc
            String originalFilename = file.getOriginalFilename();
            String extension = "";
            if (originalFilename != null && originalFilename.contains(".")) {
                extension = originalFilename.substring(originalFilename.lastIndexOf("."));
            }

            // Bước 3: Tạo tên file mới bằng UUID (tránh trùng)
            String newFilename = UUID.randomUUID().toString() + extension;

            // Bước 4: Tạo đường dẫn đầy đủ
            Path targetPath = Paths.get(uploadDir).resolve(newFilename);

            /*
             * Bước 5: Copy file từ input stream vào đĩa.
             *
             * Files.copy() — Java NIO API:
             * → Nguồn: file.getInputStream() (dữ liệu upload)
             * → Đích: targetPath (đường dẫn trên đĩa)
             * → REPLACE_EXISTING: ghi đè nếu file đã tồn tại (phòng trường hợp UUID trùng)
             *
             * Tại sao dùng Files.copy thay vì file.transferTo()?
             * → Files.copy() linh hoạt hơn, hỗ trợ nhiều option.
             * → file.transferTo() cũng OK nhưng ít option hơn.
             */
            Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);

            log.info("Đã lưu file: {} → {}", originalFilename, targetPath.toAbsolutePath());

            // Trả về đường dẫn tuyệt đối để các service khác (như Python AI) định vị chính xác
            return targetPath.toAbsolutePath().toString();

        } catch (IOException e) {
            log.error("Lỗi khi lưu file: {}", e.getMessage());
            throw new RuntimeException("Không thể lưu file: " + file.getOriginalFilename(), e);
        }
    }

    /**
     * Xóa file từ ổ đĩa.
     *
     * Được gọi khi:
     * → User xóa CV đã upload.
     * → Admin cleanup file không cần thiết.
     *
     * @param filePath Đường dẫn file cần xóa
     */
    public void deleteFile(String filePath) {
        try {
            Path path = Paths.get(filePath);
            if (Files.exists(path)) {
                Files.delete(path);
                log.info("Đã xóa file: {}", filePath);
            } else {
                log.warn("File không tồn tại, bỏ qua xóa: {}", filePath);
            }
        } catch (IOException e) {
            log.error("Lỗi khi xóa file {}: {}", filePath, e.getMessage());
            // Không throw exception — xóa file thất bại không nên crash ứng dụng
        }
    }

    /**
     * Validate file upload — chỉ chấp nhận file PDF, kích thước tối đa 5MB.
     *
     * ====================================================================
     * Tại sao validate ở đây (backend) khi frontend đã validate?
     * ====================================================================
     * → Frontend validation = UX (hiển thị lỗi nhanh cho user).
     * → Backend validation = SECURITY (không tin tưởng client — ai cũng có thể gửi request).
     * → LUÔN validate ở backend! Frontend có thể bị bypass (Postman, curl, hack).
     *
     * Các rule validate:
     * 1. File không được rỗng
     * 2. Content type phải là application/pdf
     * 3. Kích thước <= 5MB (5 * 1024 * 1024 bytes)
     *
     * @param file MultipartFile cần validate
     * @throws RuntimeException nếu file không hợp lệ
     */
    public void validatePdfFile(MultipartFile file) {
        // Rule 1: File không được rỗng
        if (file == null || file.isEmpty()) {
            throw new RuntimeException("File không được để trống");
        }

        // Rule 2: Chỉ chấp nhận PDF
        String contentType = file.getContentType();
        if (contentType == null || !contentType.equals("application/pdf")) {
            throw new RuntimeException("Chỉ chấp nhận file PDF. Bạn gửi: " + contentType);
        }

        // Rule 3: Kích thước tối đa 5MB
        long maxSize = 5 * 1024 * 1024; // 5MB in bytes
        if (file.getSize() > maxSize) {
            throw new RuntimeException(
                    String.format("File quá lớn: %.2f MB. Tối đa 5MB.",
                            file.getSize() / (1024.0 * 1024.0))
            );
        }

        log.debug("File validation OK: {}, size: {} bytes, type: {}",
                file.getOriginalFilename(), file.getSize(), contentType);
    }
}
