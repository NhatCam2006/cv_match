package com.cvmatch.repository;

import com.cvmatch.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * =====================================================
 * REPOSITORY - USER REPOSITORY
 * =====================================================
 *
 * 【REPOSITORY PATTERN LÀ GÌ?】
 * Repository = lớp trung gian giữa Business Logic (Service) và Database.
 * Service KHÔNG bao giờ viết SQL trực tiếp → gọi Repository method.
 *
 *   Controller → Service → Repository → Database
 *                            (JPA)       (PostgreSQL)
 *
 * 【JpaRepository<User, Long>】
 * - User: Entity type mà Repository này quản lý
 * - Long: Kiểu dữ liệu của @Id field trong User entity
 *
 * JpaRepository kế thừa từ:
 *   JpaRepository → PagingAndSortingRepository → CrudRepository → Repository
 *
 * 【CÁC METHOD MIỄN PHÍ (không cần viết code!)】
 *
 * Từ CrudRepository:
 *   save(entity)           → INSERT hoặc UPDATE (nếu id đã tồn tại)
 *   saveAll(entities)      → Batch save
 *   findById(id)           → SELECT * WHERE id = ? → trả Optional<User>
 *   existsById(id)         → SELECT COUNT(*) WHERE id = ? → boolean
 *   findAll()              → SELECT * → trả List<User>
 *   count()                → SELECT COUNT(*) → trả long
 *   deleteById(id)         → DELETE WHERE id = ?
 *   delete(entity)         → DELETE entity
 *   deleteAll()            → DELETE * (cẩn thận!)
 *
 * Từ PagingAndSortingRepository:
 *   findAll(Pageable)      → Phân trang + sắp xếp
 *   findAll(Sort)          → Chỉ sắp xếp
 *
 * Từ JpaRepository:
 *   flush()                → Ép Hibernate ghi pending changes xuống DB ngay
 *   saveAndFlush(entity)   → Save + flush ngay
 *   deleteAllInBatch()     → Xóa tất cả bằng 1 câu DELETE (nhanh hơn deleteAll)
 *   getReferenceById(id)   → Lazy proxy (không query ngay, chỉ khi truy cập field)
 *
 * → Với 1 interface KHÔNG có dòng code nào, ta đã có ~20 method CRUD!
 *
 * 【@Repository】
 * Annotation đánh dấu class/interface này là Repository component.
 * Thực tế: Spring Data JPA tự phát hiện interface extends JpaRepository
 * → @Repository KHÔNG bắt buộc nhưng nên có vì:
 *   1. Rõ ràng: Ai đọc code biết ngay đây là Repository
 *   2. Exception translation: chuyển JDBC exceptions thành Spring DataAccessException
 *
 * 【CÂU HỎI PHỎNG VẤN】
 * Q: Tại sao Repository là interface chứ không phải class?
 * A: Spring Data JPA tự tạo implementation class tại runtime bằng Dynamic Proxy.
 *    Ta chỉ cần khai báo method signature, Spring tự sinh SQL và implementation.
 *    → "Write less code, do more!" - triết lý Spring Boot.
 *
 * Q: save() làm INSERT hay UPDATE?
 * A: - Nếu entity.getId() == null → INSERT (entity mới)
 *    - Nếu entity.getId() != null → UPDATE (entity đã tồn tại)
 *    → Đây là lý do @Id nên dùng Long (wrapper), không phải long (primitive).
 */
@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * 【DERIVED QUERY METHOD (Query tự động từ tên method)】
     *
     * Spring Data JPA phân tích tên method và TỰ SINH SQL:
     *   findByEmail(String email)
     *   → SELECT * FROM users WHERE email = ?
     *
     * Quy tắc đặt tên:
     *   findBy + FieldName → WHERE field = ?
     *   findBy + Field1 + And + Field2 → WHERE field1 = ? AND field2 = ?
     *   findBy + Field + OrderBy + Field + Desc → ... ORDER BY field DESC
     *
     * Ví dụ thêm:
     *   findByEmailAndPassword → WHERE email = ? AND password = ?
     *   findByFullNameContaining → WHERE full_name LIKE %?%
     *   findByCreatedAtAfter → WHERE created_at > ?
     *   findByRoleOrderByCreatedAtDesc → WHERE role = ? ORDER BY created_at DESC
     *
     * 【Optional<User> - TẠI SAO DÙNG OPTIONAL?】
     * - Trước Java 8: trả User, nếu không tìm thấy → trả null → NullPointerException!
     * - Từ Java 8: trả Optional<User> → ÉP developer xử lý trường hợp "không tìm thấy".
     *
     * Cách sử dụng:
     *   // Cách 1: orElseThrow (phổ biến nhất)
     *   User user = userRepository.findByEmail(email)
     *       .orElseThrow(() -> new RuntimeException("User not found"));
     *
     *   // Cách 2: isPresent + get
     *   Optional<User> optional = userRepository.findByEmail(email);
     *   if (optional.isPresent()) {
     *       User user = optional.get();
     *   }
     *
     *   // Cách 3: orElse (giá trị mặc định)
     *   User user = userRepository.findByEmail(email).orElse(null);
     *
     * 【CÂU HỎI PHỎNG VẤN】
     * Q: Optional.get() có vấn đề gì?
     * A: Nếu Optional rỗng, .get() ném NoSuchElementException.
     *    → Nên dùng orElseThrow(), orElse(), ifPresent() thay vì .get() trực tiếp.
     */
    Optional<User> findByEmail(String email);

    /**
     * Kiểm tra email đã tồn tại trong DB hay chưa.
     *
     * existsBy + FieldName:
     *   → SELECT COUNT(*) > 0 FROM users WHERE email = ?
     *   → Trả về Boolean (true/false)
     *
     * Dùng khi đăng ký: kiểm tra email chưa ai dùng trước khi tạo user.
     *
     *   if (userRepository.existsByEmail(request.getEmail())) {
     *       throw new RuntimeException("Email đã được đăng ký");
     *   }
     *
     * ⚠️ existsBy hiệu quả hơn findBy vì:
     * - existsBy chỉ check COUNT, không load entity object
     * - findBy phải tạo entity object → tốn memory
     * → Khi chỉ cần biết "có hay không", dùng existsBy!
     */
    Boolean existsByEmail(String email);
}
