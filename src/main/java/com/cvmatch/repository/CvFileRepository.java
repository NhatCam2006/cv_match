package com.cvmatch.repository;

import com.cvmatch.entity.CvFile;
import com.cvmatch.entity.User;
import com.cvmatch.entity.Job;
import com.cvmatch.enums.CvStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * =====================================================
 * REPOSITORY - CV FILE REPOSITORY
 * =====================================================
 *
 * 【CÁC KIỂU RETURN TYPE CỦA DERIVED QUERY】
 * Spring Data JPA hỗ trợ nhiều return type cho cùng 1 query:
 *
 * 1. List<Entity>: Trả tất cả kết quả dạng List
 *    → findByUploadedById(Long userId)
 *
 * 2. Page<Entity>: Trả kết quả + thông tin phân trang (total count)
 *    → findByUploadedById(Long userId, Pageable pageable)
 *
 * 3. Slice<Entity>: Trả kết quả + hasNext (không count total)
 *    → Nhẹ hơn Page vì không cần query COUNT(*)
 *
 * 4. Stream<Entity>: Java 8 Stream (auto-close bằng try-with-resources)
 *    → Xử lý lượng data lớn không cần load hết vào memory
 *
 * 5. Optional<Entity>: Khi kỳ vọng 0 hoặc 1 kết quả
 *    → findById(Long id)
 *
 * 6. long/Long: Khi count
 *    → countByStatus(CvStatus status)
 *
 * 7. boolean: Khi check exists
 *    → existsByEmail(String email)
 *
 * 8. findByUploadedBy(User user):
 *    → Tìm theo thực thể User thay vì ID
 *
 * 【CÙNG TÊN METHOD, KHÁC PARAMETER → OVERLOADING】
 * findByUploadedById(Long userId) → trả List<CvFile>
 * findByUploadedById(Long userId, Pageable pageable) → trả Page<CvFile>
 *
 * Java cho phép method overloading: cùng tên, khác tham số.
 * Spring Data JPA biết phân biệt nhờ có/không có Pageable.
 */
@Repository
public interface CvFileRepository extends JpaRepository<CvFile, Long> {

    /**
     * Tìm tất cả CV do user upload.
     */
    List<CvFile> findByUploadedBy(User user);

    /**
     * Tìm tất cả CV do user upload (không phân trang).
     * Dùng khi user muốn xem nhanh danh sách CV của mình.
     *
     * findByUploadedById:
     *   → "UploadedBy" = field uploadedBy (User entity)
     *   → "Id" = field id của User
     *   → SQL: SELECT * FROM cv_files WHERE uploaded_by = :userId
     */
    List<CvFile> findByUploadedById(Long userId);

    /**
     * Tìm CV do user upload (có phân trang).
     * Dùng khi danh sách CV dài, cần phân trang cho UI.
     *
     * Cùng tên findByUploadedById nhưng thêm Pageable parameter
     * → Method overloading → Spring Data JPA biết trả Page thay vì List.
     *
     * Sử dụng:
     *   Pageable pageable = PageRequest.of(0, 10); // Trang 0, 10 record/trang
     *   Page<CvFile> page = cvFileRepository.findByUploadedById(userId, pageable);
     */
    Page<CvFile> findByUploadedById(Long userId, Pageable pageable);

    /**
     * 【countBy - AGGREGATE QUERY】
     * Đếm số CV theo trạng thái.
     *
     * countByStatus(CvStatus.PENDING) → SELECT COUNT(*) FROM cv_files WHERE status = 'PENDING'
     * countByStatus(CvStatus.PROCESSED) → SELECT COUNT(*) FROM cv_files WHERE status = 'PROCESSED'
     *
     * Return type = long (primitive):
     * → COUNT luôn trả giá trị (0 nếu không có record), không bao giờ null
     * → Dùng long (primitive) thay vì Long (wrapper) vì không cần null.
     *
     * Sử dụng cho Dashboard:
     *   long pendingCvs = cvFileRepository.countByStatus(CvStatus.PENDING);
     *   long processedCvs = cvFileRepository.countByStatus(CvStatus.PROCESSED);
     */
    long countByStatus(CvStatus status);

    /**
     * Tìm CV được tải lên bởi một User cụ thể cho một Job cụ thể.
     * Dùng để thực thi nghiệp vụ: Mỗi ứng viên chỉ được nộp tối đa 1 CV cho 1 Job.
     * Nếu nộp lại, ta sẽ cập nhật trên CV cũ thay vì tạo bản ghi mới.
     */
    java.util.Optional<CvFile> findByUploadedByAndJob(User uploadedBy, Job job);
}
