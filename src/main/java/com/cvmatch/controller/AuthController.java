package com.cvmatch.controller;

import com.cvmatch.dto.request.LoginRequest;
import com.cvmatch.dto.request.RegisterRequest;
import com.cvmatch.dto.response.ApiResponse;
import com.cvmatch.dto.response.AuthResponse;
import com.cvmatch.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller xử lý các API liên quan đến Authentication (Xác thực).
 *
 * ====================================================================
 * @RestController là gì?
 * ====================================================================
 * → Là annotation "2-trong-1", tương đương:
 *   @Controller + @ResponseBody
 *
 * → @Controller: đánh dấu class là controller (nhận HTTP request).
 * → @ResponseBody: kết quả trả về sẽ được serialize thành JSON/XML
 *   (thay vì render template HTML như Thymeleaf).
 *
 * So sánh:
 *   @Controller → trả về tên view (String) → Thymeleaf render thành HTML
 *   @RestController → trả về object → Jackson serialize thành JSON
 *
 * Ví dụ:
 *   @Controller:      return "login";    → render templates/login.html
 *   @RestController:  return apiResponse; → trả JSON: {"success": true, ...}
 *
 * ====================================================================
 * @RequestMapping("/api/auth")
 * ====================================================================
 * → Đặt base path (đường dẫn gốc) cho TẤT CẢ endpoint trong controller.
 * → Các method bên trong chỉ cần khai báo phần còn lại:
 *
 *   @PostMapping("/register") → URL đầy đủ: POST /api/auth/register
 *   @PostMapping("/login")    → URL đầy đủ: POST /api/auth/login
 *
 * → Quy ước đặt tên REST API:
 *   /api/            → prefix cho tất cả API
 *   /api/auth/       → nhóm authentication
 *   /api/users/      → nhóm user management
 *   /api/admin/      → nhóm admin
 *
 * ====================================================================
 * Kiến trúc phân lớp (Controller → Service → Repository):
 * ====================================================================
 *
 *   Client (Browser/Postman)
 *       ↓ HTTP POST /api/auth/login
 *   AuthController.login()          ← NHẬN request, trả response
 *       ↓ gọi
 *   AuthService.login()             ← XỬ LÝ business logic
 *       ↓ gọi
 *   UserRepository.findByEmail()    ← TRUY VẤN database
 *       ↓
 *   PostgreSQL Database
 *
 * → Controller: KHÔNG chứa business logic (chỉ nhận/trả).
 * → Service: KHÔNG biết về HTTP (không dùng HttpServletRequest).
 * → Repository: KHÔNG biết về business logic (chỉ CRUD).
 *
 * ====================================================================
 * CÂU HỎI PHỎNG VẤN:
 * ====================================================================
 * Q: @Controller vs @RestController?
 * A: @Controller trả view name (cho server-side rendering).
 *    @RestController trả object → serialize thành JSON (cho REST API).
 *    @RestController = @Controller + @ResponseBody.
 *
 * Q: Tại sao dùng ResponseEntity thay vì trả object trực tiếp?
 * A: ResponseEntity cho phép kiểm soát:
 *    - HTTP status code (200, 201, 400, 401, 500, etc.)
 *    - Response headers
 *    - Response body
 *    Trả object trực tiếp → luôn trả status 200 OK → không chuẩn REST.
 *
 * Q: @Valid làm gì?
 * A: Trigger validation trên request body (kiểm tra @NotNull, @Email, @Size, etc.)
 *    Nếu validation fail → ném MethodArgumentNotValidException → trả 400 Bad Request.
 */
@RestController
@RequestMapping("/api/auth")
@Slf4j
@RequiredArgsConstructor
public class AuthController {

    /**
     * Service xử lý logic đăng nhập/đăng ký.
     * → Constructor injection qua @RequiredArgsConstructor.
     */
    private final AuthService authService;

    /**
     * API đăng ký tài khoản mới.
     *
     * ====================================================================
     * @PostMapping("/register")
     * ====================================================================
     * → Chỉ nhận HTTP POST request tại: /api/auth/register
     * → POST được dùng khi TẠO MỚI resource (theo quy ước REST).
     *
     * HTTP Methods trong REST:
     *   GET    → đọc (Read)    → @GetMapping
     *   POST   → tạo (Create)  → @PostMapping     ← ĐANG DÙNG
     *   PUT    → sửa (Update)  → @PutMapping
     *   DELETE → xóa (Delete)  → @DeleteMapping
     *   PATCH  → sửa 1 phần   → @PatchMapping
     *
     * ====================================================================
     * @Valid
     * ====================================================================
     * → Kích hoạt Bean Validation trên RegisterRequest.
     * → Kiểm tra các annotation validation trên DTO:
     *   @NotBlank String email     → email không được rỗng
     *   @Email String email        → email phải đúng format
     *   @Size(min=6) String password → password ít nhất 6 ký tự
     *
     * → Nếu validation fail:
     *   - Spring ném MethodArgumentNotValidException
     *   - Trả 400 Bad Request (xử lý chi tiết ở Phase 6: GlobalExceptionHandler)
     *
     * ====================================================================
     * @RequestBody
     * ====================================================================
     * → Nói Spring: "Lấy JSON từ request body → chuyển thành Java object".
     * → Spring dùng Jackson library để deserialize JSON → RegisterRequest.
     *
     * Ví dụ:
     *   Request body (JSON):
     *   {
     *     "email": "user@example.com",
     *     "password": "123456",
     *     "fullName": "Nguyễn Văn A"
     *   }
     *   → Chuyển thành RegisterRequest object.
     *
     * ====================================================================
     * ResponseEntity<ApiResponse<AuthResponse>>
     * ====================================================================
     * → ResponseEntity: wrapper cho HTTP response (status + headers + body).
     * → ApiResponse<AuthResponse>: body structure thống nhất:
     *   {
     *     "success": true,
     *     "message": null,
     *     "data": {
     *       "token": "eyJhbGciOi...",
     *       "email": "user@example.com",
     *       "fullName": "Nguyễn Văn A",
     *       "role": "USER"
     *     }
     *   }
     *
     * @param request RegisterRequest từ client (đã validate)
     * @return ResponseEntity chứa ApiResponse với AuthResponse
     */
    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(
            @Valid @RequestBody RegisterRequest request
    ) {
        log.info("📨 Nhận request đăng ký: {}", request.getEmail());

        // Gọi AuthService để xử lý logic đăng ký
        AuthResponse authResponse = authService.register(request);

        // Trả về HTTP 201 CREATED (resource mới được tạo)
        // → 201 Created chuẩn hơn 200 OK khi tạo mới resource (theo REST convention)
        // → ApiResponse.success() tạo response với success=true
        return ResponseEntity
                .status(HttpStatus.CREATED)     // HTTP 201
                .body(ApiResponse.success(authResponse));
    }

    /**
     * API đăng nhập.
     *
     * → Nhận email + password → xác thực → trả JWT token.
     * → Nếu sai credentials → AuthenticationManager ném BadCredentialsException.
     * → Exception sẽ được xử lý bởi GlobalExceptionHandler (Phase 6).
     * → Tạm thời: nếu chưa có GlobalExceptionHandler, Spring trả 500 Internal Server Error.
     *
     * @param request LoginRequest từ client (email + password)
     * @return ResponseEntity chứa ApiResponse với AuthResponse (token + user info)
     */
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(
            @Valid @RequestBody LoginRequest request
    ) {
        log.info("📨 Nhận request đăng nhập: {}", request.getEmail());

        // Gọi AuthService để xử lý logic đăng nhập
        AuthResponse authResponse = authService.login(request);

        // Trả về HTTP 200 OK (đăng nhập thành công)
        // → Dùng ResponseEntity.ok() = ResponseEntity.status(200)
        return ResponseEntity.ok(ApiResponse.success(authResponse));
    }
}
