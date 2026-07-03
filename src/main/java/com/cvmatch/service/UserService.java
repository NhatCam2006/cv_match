package com.cvmatch.service;

import com.cvmatch.entity.User;
import com.cvmatch.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Service quản lý nghiệp vụ liên quan đến User.
 *
 * ====================================================================
 * @Service là gì?
 * ====================================================================
 * → @Service là specialization (phiên bản chuyên biệt) của @Component.
 * → Đánh dấu class này thuộc tầng Service (business logic layer).
 * → Spring tự động tạo bean cho class này khi khởi động (Component Scan).
 *
 * Trong kiến trúc 3 tầng (3-layer architecture):
 *   Controller → Service → Repository
 *   - Controller: nhận request, trả response
 *   - Service: XỬ LÝ NGHIỆP VỤ (business logic) ← class này
 *   - Repository: thao tác database
 *
 * Câu hỏi phỏng vấn:
 * Q: @Service khác gì @Component?
 * A: Về kỹ thuật → GIỐNG NHAU (đều đăng ký bean vào IoC Container).
 *    Về ngữ nghĩa → @Service cho thấy class này là business logic layer.
 *    Spring có thể thêm xử lý đặc biệt cho @Service trong tương lai.
 *
 * ====================================================================
 * Constructor Injection (Best Practice)
 * ====================================================================
 * → Có 3 cách inject dependency trong Spring:
 *   1. Field Injection: @Autowired trên field → KHÔNG NÊN dùng
 *   2. Setter Injection: @Autowired trên setter → ít dùng
 *   3. Constructor Injection: inject qua constructor → NÊN DÙNG ✅
 *
 * Tại sao Constructor Injection tốt nhất?
 *   - Dependencies là final → immutable (an toàn, không bị thay đổi)
 *   - Dễ viết unit test (truyền mock qua constructor)
 *   - Nếu quên dependency → compile error ngay (không phải runtime)
 *   - Khi class có quá nhiều dependency → dễ nhận ra class quá lớn
 *
 * @RequiredArgsConstructor (Lombok):
 *   → Tự sinh constructor với TẤT CẢ field có từ khóa "final".
 *   → Kết hợp với Spring: Spring tự inject các bean qua constructor này.
 *   → Khi class chỉ có 1 constructor → Spring tự dùng nó (không cần @Autowired).
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class UserService {

    /**
     * Inject UserRepository — tầng truy cập database cho bảng users.
     *
     * "final" rất quan trọng:
     * → Biến phải được gán giá trị trong constructor (Lombok sẽ làm).
     * → Sau khi gán, không thể thay đổi → đảm bảo thread-safe.
     * → Không có "final" → @RequiredArgsConstructor sẽ KHÔNG tạo parameter cho field này!
     */
    private final UserRepository userRepository;

    /**
     * Tìm User theo ID.
     *
     * ====================================================================
     * Xử lý trường hợp "không tìm thấy" (Not Found)
     * ====================================================================
     * userRepository.findById(id) trả về Optional<User>.
     *
     * Optional là gì?
     * → Container có thể chứa hoặc KHÔNG chứa giá trị.
     * → Tránh NullPointerException — Java 8+ best practice.
     *
     * .orElseThrow(() -> new RuntimeException(...)):
     * → Nếu có User → trả về User.
     * → Nếu KHÔNG có → ném exception với message rõ ràng.
     *
     * Trong production thực tế:
     * → Nên tạo custom exception: ResourceNotFoundException
     * → Dùng @ControllerAdvice để xử lý exception tập trung
     * → Trả về HTTP 404 thay vì 500
     *
     * @param id ID của user cần tìm
     * @return User entity
     * @throws RuntimeException nếu không tìm thấy user
     */
    public User getUserById(Long id) {
        log.debug("Tìm user theo ID: {}", id);
        return userRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Không tìm thấy user với ID: {}", id);
                    return new RuntimeException("Không tìm thấy user với ID: " + id);
                });
    }

    /**
     * Tìm User theo email.
     *
     * Method này được sử dụng nhiều trong authentication/authorization:
     * → Khi user đăng nhập → tìm user bằng email.
     * → Khi cần lấy thông tin user hiện tại từ JWT token (token chứa email).
     *
     * ====================================================================
     * Custom Query Method trong Repository
     * ====================================================================
     * findByEmail() là method tự viết trong UserRepository:
     *   Optional<User> findByEmail(String email);
     *
     * Spring Data JPA tự tạo SQL query từ tên method:
     *   findByEmail → SELECT * FROM users WHERE email = ?
     *
     * Đây gọi là "Query Method" hay "Derived Query" — không cần viết SQL!
     *
     * @param email Email của user cần tìm
     * @return User entity
     * @throws RuntimeException nếu không tìm thấy user
     */
    public User getUserByEmail(String email) {
        log.debug("Tìm user theo email: {}", email);
        return userRepository.findByEmail(email)
                .orElseThrow(() -> {
                    log.error("Không tìm thấy user với email: {}", email);
                    return new RuntimeException("Không tìm thấy user với email: " + email);
                });
    }
}
