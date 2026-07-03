package com.cvmatch.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * =====================================================
 * DTO - LOGIN REQUEST (Yêu cầu đăng nhập)
 * =====================================================
 *
 * 【DTO LÀ GÌ? TẠI SAO CẦN DTO?】
 * DTO = Data Transfer Object = Đối tượng truyền dữ liệu.
 *
 * Tại sao KHÔNG trả Entity trực tiếp cho client?
 * 1. Bảo mật: Entity User có trường password → không được gửi cho client!
 * 2. Tách biệt tầng: Entity gắn với DB, DTO gắn với API
 *    → Thay đổi DB không ảnh hưởng API và ngược lại.
 * 3. Tùy chỉnh: DTO chỉ chứa đúng các field client cần, không thừa không thiếu.
 * 4. Validation: DTO có thể có annotation validate (@NotBlank, @Email...)
 *    → Entity thì không nên có logic validate của API.
 *
 * 【REQUEST DTO vs RESPONSE DTO】
 * - Request DTO: Dữ liệu client GỬI lên server (LoginRequest, RegisterRequest)
 *   → Có validation annotations (@NotBlank, @Email, @Size...)
 * - Response DTO: Dữ liệu server TRẢ VỀ cho client (AuthResponse, JobResponse)
 *   → Không cần validation, chỉ chứa dữ liệu đã được xử lý
 *
 * 【LOMBOK ANNOTATIONS GIẢI THÍCH】
 *
 * @Data = tổ hợp của:
 *   - @Getter: tạo getXxx() cho mọi field
 *   - @Setter: tạo setXxx() cho mọi field
 *   - @ToString: tạo toString() in ra tất cả field
 *   - @EqualsAndHashCode: tạo equals() và hashCode()
 *   - @RequiredArgsConstructor: tạo constructor cho final fields
 *   → Tiết kiệm hàng chục dòng boilerplate code!
 *
 * @Builder: cho phép tạo object theo Builder Pattern:
 *   LoginRequest.builder().email("a@b.com").password("123").build()
 *   → Code dễ đọc hơn new LoginRequest("a@b.com", "123")
 *
 * @NoArgsConstructor: tạo constructor không tham số → LoginRequest()
 *   → Jackson (JSON deserializer) CẦN constructor này để tạo object từ JSON.
 *
 * @AllArgsConstructor: tạo constructor đầy đủ tham số
 *   → @Builder CẦN constructor này để hoạt động.
 *
 * 【CÂU HỎI PHỎNG VẤN】
 * Q: @Data có nhược điểm gì?
 * A: @Data tạo @EqualsAndHashCode dùng TẤT CẢ field. Với Entity JPA,
 *    điều này gây vấn đề vì lazy-loaded fields có thể trigger query.
 *    → Với Entity: dùng @Getter @Setter riêng, override equals/hashCode theo id.
 *    → Với DTO: dùng @Data thoải mái vì DTO không liên quan đến JPA.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginRequest {

    /**
     * 【@NotBlank】
     * Kiểm tra: không null, không empty (""), không chỉ có khoảng trắng ("   ").
     * So sánh:
     * - @NotNull: chỉ kiểm tra != null (cho phép "" và "   ")
     * - @NotEmpty: kiểm tra != null && != "" (cho phép "   ")
     * - @NotBlank: kiểm tra tất cả + trim khoảng trắng (nghiêm ngặt nhất)
     * → Với String, luôn dùng @NotBlank!
     *
     * 【@Email】
     * Kiểm tra format email hợp lệ (có @, có domain).
     * Ví dụ: "abc" → FAIL, "abc@gmail.com" → PASS
     *
     * 【message】
     * Thông báo lỗi trả về cho client khi validation fail.
     * Nếu không khai báo message, Spring dùng message mặc định tiếng Anh.
     */
    @NotBlank(message = "Email không được để trống")
    @Email(message = "Email không đúng định dạng")
    private String email;

    /**
     * Password: mật khẩu đăng nhập.
     * Ở đây chỉ cần @NotBlank vì login không cần validate độ dài
     * (register mới cần @Size).
     */
    @NotBlank(message = "Mật khẩu không được để trống")
    private String password;
}
