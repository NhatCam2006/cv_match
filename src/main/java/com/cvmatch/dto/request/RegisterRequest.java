package com.cvmatch.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * =====================================================
 * DTO - REGISTER REQUEST (Yêu cầu đăng ký tài khoản)
 * =====================================================
 *
 * 【VALIDATION TRONG SPRING BOOT】
 * Spring Boot sử dụng Bean Validation (JSR 380) để validate input.
 * Dependency: spring-boot-starter-validation (đã thêm trong pom.xml)
 *
 * Quy trình validation:
 * 1. Client gửi JSON → Spring deserialize thành DTO object
 * 2. Nếu Controller có @Valid trước @RequestBody → Spring tự validate
 * 3. Nếu validation fail → Spring ném MethodArgumentNotValidException
 * 4. Exception handler bắt và trả về thông báo lỗi cho client
 *
 * Ví dụ trong Controller:
 *   @PostMapping("/register")
 *   public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request) {
 *       // Code ở đây CHỈ chạy khi validation PASS
 *   }
 *
 * 【@Valid vs @Validated】
 * - @Valid: annotation chuẩn của Jakarta (javax), dùng cho @RequestBody
 * - @Validated: annotation của Spring, hỗ trợ thêm validation groups
 * → Phần lớn trường hợp dùng @Valid là đủ.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegisterRequest {

    /**
     * Email đăng ký: phải đúng định dạng email và không trùng với tài khoản đã có.
     * Validation format bằng @Email, kiểm tra trùng bằng logic trong Service.
     */
    @NotBlank(message = "Email không được để trống")
    @Email(message = "Email không đúng định dạng")
    private String email;

    /**
     * 【@Size(min = 6)】
     * Kiểm tra độ dài chuỗi: password phải có ít nhất 6 ký tự.
     * Có thể dùng cả min và max: @Size(min = 6, max = 100)
     *
     * Lưu ý thứ tự validation:
     * - @NotBlank kiểm tra trước (không null, không rỗng)
     * - @Size kiểm tra sau (đủ độ dài)
     * → Nếu password = null, @NotBlank fail trước, @Size không cần chạy.
     *
     * ⚠️ QUAN TRỌNG: Password ở đây là plain text từ client.
     * Trong Service, ta sẽ hash bằng BCryptPasswordEncoder trước khi lưu DB.
     * KHÔNG BAO GIỜ lưu plain text password vào database!
     */
    @NotBlank(message = "Mật khẩu không được để trống")
    @Size(min = 6, message = "Mật khẩu phải có ít nhất 6 ký tự")
    private String password;

    /**
     * Họ tên đầy đủ của người dùng.
     * @NotBlank đảm bảo user phải nhập tên, không được bỏ trống.
     */
    @NotBlank(message = "Họ tên không được để trống")
    private String fullName;
}
