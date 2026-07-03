package com.cvmatch.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * =====================================================
 * DTO - AUTH RESPONSE (Phản hồi xác thực)
 * =====================================================
 *
 * 【MỤC ĐÍCH】
 * Trả về cho client sau khi đăng nhập/đăng ký thành công.
 * Chứa JWT token + thông tin cơ bản của user.
 *
 * 【JWT TOKEN FLOW】
 *
 *   Client                    Server
 *     │                          │
 *     │── POST /api/auth/login ─→│  (gửi email + password)
 *     │                          │
 *     │                    Xác thực đúng
 *     │                    Tạo JWT token
 *     │                          │
 *     │←── AuthResponse ────────│  (trả về token + user info)
 *     │                          │
 *     │── GET /api/jobs ────────→│  (gửi kèm token trong Header)
 *     │   Authorization: Bearer xxx   │
 *     │                          │
 *     │←── Data ────────────────│  (trả về dữ liệu)
 *
 * 【TẠI SAO TRẢ VỀ CẢ USER INFO?】
 * Client cần biết ngay: user là ai, role gì → để hiển thị UI phù hợp.
 * Ví dụ:
 * - Role = ADMIN → hiện menu "Quản lý Job", "Dashboard"
 * - Role = USER  → chỉ hiện menu "Upload CV", "Xem kết quả"
 *
 * Nếu chỉ trả token, client phải gọi thêm API /api/users/me
 * → tốn thêm 1 request, trải nghiệm chậm hơn.
 *
 * 【BẢO MẬT】
 * ⚠️ KHÔNG trả về password, id trong response!
 * Chỉ trả thông tin cần thiết cho client hiển thị UI.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {

    /**
     * JWT Token: chuỗi mã hóa chứa thông tin xác thực.
     * Client lưu token này (localStorage hoặc cookie)
     * và gửi kèm trong mọi request tiếp theo.
     *
     * Format: "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOi..." (3 phần ngăn bởi dấu chấm)
     */
    private String token;

    /**
     * Email của user (dùng làm identifier hiển thị).
     */
    private String email;

    /**
     * Họ tên đầy đủ (hiển thị trên UI: "Xin chào, Nguyễn Văn A").
     */
    private String fullName;

    /**
     * Role dạng String: "USER" hoặc "ADMIN".
     * Dùng String thay vì Enum vì DTO không nên phụ thuộc vào Enum nội bộ.
     * → Nếu sau này thêm role MODERATOR, client vẫn nhận được String bình thường.
     */
    private String role;
}
