package com.cvmatch.repository;

import com.cvmatch.entity.Job;
import com.cvmatch.enums.JobStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * =====================================================
 * REPOSITORY - JOB REPOSITORY
 * =====================================================
 *
 * 【DERIVED QUERY METHODS - NÂNG CAO】
 * Repository này demo thêm các kiểu derived query:
 * - findBy + Enum field (findByStatus)
 * - findBy + nested field (findByCreatedById → createdBy.id)
 * - Phân trang với Page + Pageable
 *
 * 【NESTED PROPERTY ACCESS】
 * findByCreatedById(Long userId):
 *   "CreatedBy" = field "createdBy" trong Job entity (kiểu User)
 *   "Id" = field "id" trong User entity
 *   → Truy cập nested: job.createdBy.id
 *   → SQL: SELECT * FROM jobs WHERE created_by = ?
 *
 * Spring Data tự hiểu cách navigate quan hệ @ManyToOne/@OneToOne
 * để tạo JOIN hoặc WHERE clause phù hợp.
 *
 * ⚠️ Nếu field name bị nhập nhằng (VD: entity có cả "createdById" và "createdBy.id"),
 * dùng _ để phân tách: findByCreatedBy_Id (ít gặp, nhưng nên biết).
 */
@Repository
public interface JobRepository extends JpaRepository<Job, Long> {

    /**
     * Tìm job theo trạng thái (ACTIVE/CLOSED).
     * → SELECT * FROM jobs WHERE status = ?
     *
     * 【ENUM PARAMETER】
     * JPA tự chuyển enum thành String (vì @Enumerated(EnumType.STRING)):
     *   findByStatus(JobStatus.ACTIVE) → WHERE status = 'ACTIVE'
     *
     * Return type = List<Job>:
     *   Có thể trả về 0, 1, hoặc nhiều kết quả → List phù hợp.
     *   (Optional chỉ dùng khi kỳ vọng TỐI ĐA 1 kết quả)
     */
    List<Job> findByStatus(JobStatus status);

    /**
     * Tìm job theo người tạo (ADMIN).
     *
     * 【NESTED FIELD QUERY】
     * "CreatedBy" → navigates đến field createdBy (User entity)
     * "Id" → truy cập field id của User
     *
     * Hibernate sinh SQL:
     *   SELECT j.* FROM jobs j WHERE j.created_by = :userId
     *
     * Lưu ý: KHÔNG cần JOIN vì created_by đã là FK trực tiếp trong bảng jobs.
     * Nếu muốn query theo user.email:
     *   findByCreatedByEmail(String email) → WHERE j.created_by IN (SELECT id FROM users WHERE email = ?)
     */
    List<Job> findByCreatedById(Long userId);

    /**
     * 【PHÂN TRANG (PAGINATION)】
     *
     * Tại sao cần phân trang?
     * Nếu có 10,000 job → load hết = chậm, tốn memory, client render không nổi.
     * Phân trang: mỗi lần chỉ load 10-20 job → nhanh, tiết kiệm resource.
     *
     * 【Page<Job>】
     * Object chứa kết quả + thông tin phân trang:
     *   - getContent(): List<Job> dữ liệu trang hiện tại
     *   - getTotalPages(): tổng số trang
     *   - getTotalElements(): tổng số record
     *   - getNumber(): trang hiện tại (0-indexed)
     *   - getSize(): số record mỗi trang
     *   - hasNext(): còn trang tiếp không
     *   - hasPrevious(): có trang trước không
     *
     * 【Pageable】
     * Object chứa yêu cầu phân trang (trang nào, bao nhiêu record, sort gì):
     *
     *   // Trang 0, mỗi trang 10 record, sort theo createdAt giảm dần
     *   Pageable pageable = PageRequest.of(0, 10, Sort.by("createdAt").descending());
     *   Page<Job> page = jobRepository.findByStatus(JobStatus.ACTIVE, pageable);
     *
     * Trong Controller, Spring tự tạo Pageable từ query params:
     *   GET /api/jobs?page=0&size=10&sort=createdAt,desc
     *   → Spring tự inject Pageable vào Controller method parameter.
     *
     * 【CÂU HỎI PHỎNG VẤN】
     * Q: Page khác Slice như thế nào?
     * A: - Page: query thêm COUNT(*) để biết tổng số record → tốn 1 query phụ
     *    - Slice: KHÔNG query COUNT, chỉ biết "có trang tiếp không" → nhẹ hơn
     *    → Nếu không cần "tổng X trang", dùng Slice tiết kiệm hơn.
     *
     * Q: Phân trang offset-based có nhược điểm gì?
     * A: Khi offset lớn (trang 1000), DB vẫn phải scan qua tất cả record trước đó.
     *    → Chậm! Giải pháp: cursor-based pagination (dùng WHERE id > lastId).
     */
    Page<Job> findByStatus(JobStatus status, Pageable pageable);

    /**
     * Đếm số lượng Job theo trạng thái.
     */
    long countByStatus(JobStatus status);
}
