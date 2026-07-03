package com.cvmatch.enums;

/**
 * =====================================================
 * ENUM ROLE - Phân quyền người dùng
 * =====================================================
 *
 * 【ENUM LÀ GÌ?】
 * Enum (Enumeration) = kiểu dữ liệu đặc biệt chứa tập hợp hằng số cố định.
 * Thay vì dùng String "USER", "ADMIN" (dễ viết sai, không kiểm soát được),
 * ta dùng Enum để compiler kiểm tra tại compile-time.
 *
 * Ví dụ: Role.USER thay vì "USER" → không thể viết sai thành "USRE".
 *
 * 【TẠI SAO DÙNG ENUM CHO ROLE?】
 * 1. Type-safe: Compiler bắt lỗi nếu truyền sai giá trị
 * 2. Tập trung quản lý: Tất cả role ở một chỗ, dễ thêm/bớt
 * 3. IDE hỗ trợ: Auto-complete, refactor dễ dàng
 * 4. Tương thích JPA: Lưu vào DB dưới dạng String hoặc số
 *
 * 【LIÊN QUAN SPRING SECURITY】
 * Spring Security sử dụng role để phân quyền:
 * - @PreAuthorize("hasRole('ADMIN')") → chỉ ADMIN mới truy cập được
 * - Trong SecurityConfig: .requestMatchers("/admin/**").hasRole("ADMIN")
 *
 * 【CÂU HỎI PHỎNG VẤN】
 * Q: Enum có phải là class không?
 * A: Có! Enum trong Java thực chất là class kế thừa java.lang.Enum.
 *    Nó có thể có field, method, constructor (private).
 *
 * Q: Tại sao Enum là singleton?
 * A: Mỗi giá trị enum chỉ có DUY NHẤT 1 instance trong JVM.
 *    → Enum là cách implement Singleton pattern tốt nhất (theo Joshua Bloch).
 */
public enum Role {

    /**
     * USER: Người dùng thường.
     * - Được upload CV
     * - Xem kết quả match của mình
     * - KHÔNG được tạo Job hoặc quản lý hệ thống
     */
    USER,

    /**
     * ADMIN: Quản trị viên.
     * - Tạo, sửa, xóa Job (mô tả công việc)
     * - Xem tất cả CV và kết quả match
     * - Quản lý người dùng
     * - Có toàn quyền trên hệ thống
     */
    ADMIN
}
