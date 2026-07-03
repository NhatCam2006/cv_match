package com.cvmatch.service;

import com.cvmatch.dto.request.LoginRequest;
import com.cvmatch.dto.request.RegisterRequest;
import com.cvmatch.dto.response.AuthResponse;
import com.cvmatch.entity.User;
import com.cvmatch.enums.Role;
import com.cvmatch.repository.UserRepository;
import com.cvmatch.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Service xử lý logic nghiệp vụ cho Authentication (Xác thực).
 *
 * ====================================================================
 * @Service là gì?
 * ====================================================================
 * → Annotation đánh dấu class thuộc BUSINESS LOGIC LAYER (tầng nghiệp vụ).
 * → Là một dạng đặc biệt của @Component.
 * → Spring tự tạo instance và đưa vào IoC Container.
 *
 * Kiến trúc phân lớp (Layered Architecture):
 *   Controller → Service → Repository → Database
 *       ↑           ↑          ↑
 *    Nhận request  Logic    Truy vấn DB
 *    Trả response  xử lý
 *
 * → Service layer chứa BUSINESS LOGIC.
 * → KHÔNG chứa logic HTTP (đó là việc của Controller).
 * → KHÔNG chứa SQL/query (đó là việc của Repository).
 *
 * ====================================================================
 * @Slf4j (Lombok) là gì?
 * ====================================================================
 * → Tự tạo Logger instance:
 *   private static final Logger log = LoggerFactory.getLogger(AuthService.class);
 * → Dùng log.info(), log.debug(), log.error() để ghi log.
 * → Tại sao cần log?
 *   - Debug khi lỗi xảy ra
 *   - Audit trail (ai đăng nhập lúc nào)
 *   - Monitoring (theo dõi hệ thống)
 *
 * ====================================================================
 * Luồng xác thực tổng quan:
 * ====================================================================
 *
 * ĐĂNG KÝ (Register):
 *   1. Kiểm tra email đã tồn tại chưa
 *   2. Mã hóa password bằng BCrypt
 *   3. Tạo User entity → lưu vào DB
 *   4. Tạo JWT token
 *   5. Trả về AuthResponse (token + thông tin user)
 *
 * ĐĂNG NHẬP (Login):
 *   1. AuthenticationManager xác thực (email + password)
 *      → Bên trong: load user từ DB, so sánh BCrypt hash
 *   2. Nếu thành công → tạo JWT token
 *   3. Trả về AuthResponse (token + thông tin user)
 *
 * ====================================================================
 * CÂU HỎI PHỎNG VẤN:
 * ====================================================================
 * Q: Tại sao không so sánh password trực tiếp mà phải dùng AuthenticationManager?
 * A: AuthenticationManager là abstraction layer:
 *    - Tự động dùng PasswordEncoder để so sánh BCrypt hash
 *    - Trigger các event (login success/failure)
 *    - Hỗ trợ nhiều AuthenticationProvider (LDAP, OAuth, etc.)
 *    - Single Responsibility: AuthService không cần biết cách so sánh password
 *
 * Q: Tại sao lưu User với Role.USER mặc định?
 * A: Nguyên tắc LEAST PRIVILEGE — user mới chỉ có quyền tối thiểu.
 *    Admin phải được tạo riêng (qua data.sql hoặc API admin).
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class AuthService {

    /**
     * Repository để truy vấn và lưu User vào database.
     */
    private final UserRepository userRepository;

    /**
     * Password encoder (BCrypt) để mã hóa password trước khi lưu.
     *
     * Tại sao KHÔNG BAO GIỜ lưu password dạng plain text?
     * → Nếu database bị lộ → hacker có TẤT CẢ password.
     * → Dùng BCrypt hash → hacker chỉ có hash, không thể giải mã ngược.
     * → Ngay cả developer cũng KHÔNG NÊN thấy password thật.
     */
    private final PasswordEncoder passwordEncoder;

    /**
     * Utility class để tạo và xác thực JWT token.
     */
    private final JwtUtil jwtUtil;

    /**
     * AuthenticationManager — quản lý quá trình xác thực.
     *
     * Khi gọi authenticationManager.authenticate():
     * → Spring Security tự động:
     *   1. Gọi CustomUserDetailsService.loadUserByUsername(email)
     *   2. Lấy UserDetails (chứa hashed password từ DB)
     *   3. Dùng PasswordEncoder.matches(rawPassword, hashedPassword)
     *   4. Nếu khớp → return Authentication (thành công)
     *   5. Nếu không → throw BadCredentialsException
     */
    private final AuthenticationManager authenticationManager;

    /**
     * Đăng ký tài khoản mới.
     *
     * Luồng xử lý:
     *   1. Kiểm tra email đã tồn tại → ném exception nếu trùng
     *   2. Mã hóa password bằng BCrypt
     *   3. Tạo User entity với role USER (mặc định)
     *   4. Lưu vào database
     *   5. Tạo JWT token cho user mới
     *   6. Trả về AuthResponse
     *
     * @param request RegisterRequest chứa email, password, fullName
     * @return AuthResponse chứa JWT token và thông tin user
     * @throws RuntimeException nếu email đã tồn tại (Phase 6 sẽ dùng custom exception)
     */
    public AuthResponse register(RegisterRequest request) {
        log.info("📝 Đăng ký tài khoản mới với email: {}", request.getEmail());

        // ============================================================
        // BƯỚC 1: Kiểm tra email đã tồn tại chưa
        // ============================================================
        // → existsByEmail trả về boolean (nhanh hơn findByEmail vì không load toàn bộ entity)
        // → Nếu đã tồn tại → ném RuntimeException
        // → Phase 6 sẽ thay bằng custom exception (EmailAlreadyExistsException)
        if (userRepository.existsByEmail(request.getEmail())) {
            log.warn("⚠️ Email đã tồn tại: {}", request.getEmail());
            throw new RuntimeException("Email đã được sử dụng: " + request.getEmail());
        }

        // ============================================================
        // BƯỚC 2: Tạo User entity
        // ============================================================
        // → @Builder (Lombok) tạo Builder pattern:
        //   User.builder().email(...).password(...).build()
        //   → Dễ đọc hơn constructor có nhiều tham số.
        //
        // → passwordEncoder.encode(): mã hóa password bằng BCrypt
        //   "admin123" → "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy"
        //   → Mỗi lần gọi encode() cho cùng password → kết quả KHÁC NHAU (do random salt).
        //
        // → Role.USER: user mới luôn có role USER (nguyên tắc Least Privilege).
        User user = User.builder()
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))  // ⚠️ MÃ HÓA!
                .fullName(request.getFullName())
                .role(Role.USER)  // Mặc định: role USER
                .build();

        // ============================================================
        // BƯỚC 3: Lưu User vào database
        // ============================================================
        // → userRepository.save() gọi SQL INSERT (JPA/Hibernate).
        // → Trả về entity đã lưu (với id được generate bởi DB).
        User savedUser = userRepository.save(user);
        log.info("✅ Đã tạo tài khoản mới: {} (ID: {})", savedUser.getEmail(), savedUser.getId());

        // ============================================================
        // BƯỚC 4: Tạo JWT token cho user mới đăng ký
        // ============================================================
        // → User đăng ký xong → tự động đăng nhập (không cần login lại).
        // → Tạo JWT token với email là subject.
        String token = jwtUtil.generateToken(savedUser.getEmail());

        // ============================================================
        // BƯỚC 5: Trả về AuthResponse
        // ============================================================
        // → Chứa token + thông tin user cơ bản.
        // → Client lưu token → dùng cho các request tiếp theo.
        return AuthResponse.builder()
                .token(token)
                .email(savedUser.getEmail())
                .fullName(savedUser.getFullName())
                .role(savedUser.getRole().name())  // Role.USER → "USER"
                .build();
    }

    /**
     * Đăng nhập tài khoản.
     *
     * Luồng xử lý:
     *   1. AuthenticationManager xác thực email + password
     *      → Bên trong: load user từ DB, so sánh BCrypt hash
     *      → Nếu sai → ném BadCredentialsException
     *   2. Tìm User entity từ DB (để lấy thông tin fullName, role)
     *   3. Tạo JWT token
     *   4. Trả về AuthResponse
     *
     * @param request LoginRequest chứa email và password
     * @return AuthResponse chứa JWT token và thông tin user
     * @throws org.springframework.security.core.AuthenticationException nếu sai credentials
     */
    public AuthResponse login(LoginRequest request) {
        log.info("🔐 Đăng nhập với email: {}", request.getEmail());

        // ============================================================
        // BƯỚC 1: Xác thực email + password bằng AuthenticationManager
        // ============================================================
        // UsernamePasswordAuthenticationToken(email, password):
        // → Tạo Authentication object CHƯA xác thực (isAuthenticated = false).
        // → Chứa credentials: email (principal) + password (credentials).
        //
        // authenticationManager.authenticate():
        // → Delegate cho DaoAuthenticationProvider:
        //   1. Gọi CustomUserDetailsService.loadUserByUsername(email)
        //   2. Lấy UserDetails (chứa BCrypt hashed password từ DB)
        //   3. Gọi BCryptPasswordEncoder.matches("rawPassword", "hashedPassword")
        //   4. Nếu khớp → trả Authentication (isAuthenticated = true)
        //   5. Nếu không → ném BadCredentialsException
        //
        // → Nếu exception bị ném → method này dừng ngay → không đến bước 2.
        // → Exception sẽ được xử lý bởi Controller (try-catch hoặc @ExceptionHandler).
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getEmail(),     // principal (username)
                        request.getPassword()   // credentials (password)
                )
        );

        log.debug("✅ Xác thực thành công cho email: {}", request.getEmail());

        // ============================================================
        // BƯỚC 2: Tìm User entity để lấy thông tin chi tiết
        // ============================================================
        // → Sau authenticate() thành công, ta biết chắc user tồn tại.
        // → Nhưng vẫn cần load User entity để lấy fullName, role.
        // → orElseThrow ở đây là phòng trường hợp race condition
        //   (user bị xóa giữa lúc authenticate và findByEmail — rất hiếm).
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new RuntimeException(
                        "Không tìm thấy user sau khi xác thực: " + request.getEmail()
                ));

        // ============================================================
        // BƯỚC 3: Tạo JWT token
        // ============================================================
        String token = jwtUtil.generateToken(user.getEmail());
        log.info("🔑 Đã tạo JWT token cho: {} (role: {})", user.getEmail(), user.getRole());

        // ============================================================
        // BƯỚC 4: Trả về AuthResponse
        // ============================================================
        return AuthResponse.builder()
                .token(token)
                .email(user.getEmail())
                .fullName(user.getFullName())
                .role(user.getRole().name())
                .build();
    }
}
