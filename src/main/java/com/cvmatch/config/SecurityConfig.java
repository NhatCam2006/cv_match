package com.cvmatch.config;

import com.cvmatch.service.CustomUserDetailsService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Cấu hình bảo mật (Security Configuration) cho ứng dụng.
 *
 * ====================================================================
 * @Configuration
 * ====================================================================
 * → Đánh dấu class này là nguồn cấu hình Spring.
 * → Spring sẽ gọi các @Bean method và quản lý kết quả trả về.
 *
 * ====================================================================
 * @EnableWebSecurity
 * ====================================================================
 * → Kích hoạt Spring Security cho ứng dụng web.
 * → Tự động đăng ký các filter cần thiết vào filter chain.
 * → Từ Spring Boot 3.x, @EnableWebSecurity không còn bắt buộc
 *   (auto-configuration tự thêm), nhưng NÊN khai báo rõ ràng
 *   để code dễ đọc và dễ hiểu.
 *
 * ====================================================================
 * @EnableMethodSecurity
 * ====================================================================
 * → Cho phép phân quyền ở MỨC METHOD (không chỉ ở URL).
 * → Kích hoạt các annotation:
 *   - @PreAuthorize("hasRole('ADMIN')") → kiểm tra TRƯỚC khi gọi method
 *   - @PostAuthorize("returnObject.owner == authentication.name") → kiểm tra SAU
 *   - @Secured("ROLE_ADMIN") → đơn giản hơn @PreAuthorize
 *
 * → Ví dụ sử dụng:
 *   @PreAuthorize("hasRole('ADMIN')")
 *   public void deleteUser(Long id) { ... }
 *   → Chỉ ADMIN mới gọi được method này.
 *
 * ====================================================================
 * Spring Security Filter Chain — KIẾN TRÚC:
 * ====================================================================
 *
 *   HTTP Request
 *       ↓
 *   ┌─────────────────────────────────────────────┐
 *   │           DelegatingFilterProxy              │ ← Servlet Filter
 *   │               ↓                              │
 *   │      FilterChainProxy                        │ ← Spring Security
 *   │               ↓                              │
 *   │  ┌─────────────────────────────────┐         │
 *   │  │    SecurityFilterChain          │         │
 *   │  │                                 │         │
 *   │  │  1. CorsFilter                  │         │
 *   │  │  2. CsrfFilter (disabled)       │         │
 *   │  │  3. JwtAuthenticationFilter ★   │ ← CỦA TA
 *   │  │  4. UsernamePasswordAuthFilter  │         │
 *   │  │  5. ExceptionTranslationFilter  │         │
 *   │  │  6. AuthorizationFilter         │         │
 *   │  └─────────────────────────────────┘         │
 *   └─────────────────────────────────────────────┘
 *       ↓
 *   DispatcherServlet → Controller
 *
 * ====================================================================
 * CÂU HỎI PHỎNG VẤN:
 * ====================================================================
 * Q: Tại sao disable CSRF cho REST API?
 * A: CSRF attack xảy ra khi attacker lợi dụng cookie session.
 *    REST API dùng JWT (stateless, không dùng cookie session)
 *    → CSRF không áp dụng → disable để tránh lỗi 403 khi POST.
 *    → Nếu dùng cookie-based auth → PHẢI bật CSRF!
 *
 * Q: STATELESS session nghĩa là gì?
 * A: Server KHÔNG tạo/lưu HttpSession cho mỗi user.
 *    Mỗi request phải tự chứng minh danh tính (qua JWT token).
 *    → Tiết kiệm bộ nhớ server.
 *    → Dễ scale (load balancer không cần sticky session).
 *
 * Q: Thứ tự authorizeHttpRequests quan trọng không?
 * A: CÓ! Spring Security kiểm tra từ trên xuống, match đầu tiên sẽ được áp dụng.
 *    → Đặt permit rules TRƯỚC, restrict rules SAU.
 *    → anyRequest().authenticated() LUÔN ĐẶT CUỐI CÙNG.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    /**
     * JWT filter tùy chỉnh — xác thực token trước mỗi request.
     * → Được inject qua constructor (RequiredArgsConstructor).
     */
    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    /**
     * Service để load UserDetails từ database.
     * → Spring Security dùng để tìm user khi xác thực.
     */
    private final CustomUserDetailsService customUserDetailsService;

    /**
     * Cấu hình SecurityFilterChain — QUY TẮC BẢO MẬT CHÍNH.
     *
     * ====================================================================
     * SecurityFilterChain vs WebSecurityConfigurerAdapter (cũ):
     * ====================================================================
     * → Trước Spring Security 5.7: extends WebSecurityConfigurerAdapter (ĐÃ DEPRECATED).
     * → Từ Spring Security 5.7+: dùng @Bean SecurityFilterChain (CÁCH MỚI).
     * → Cách mới linh hoạt hơn: có thể khai báo NHIỀU SecurityFilterChain
     *   cho các URL pattern khác nhau.
     *
     * @param http HttpSecurity builder để cấu hình security rules
     * @return SecurityFilterChain đã cấu hình
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        http
            // ============================================================
            // 1. CSRF (Cross-Site Request Forgery) — TẮT
            // ============================================================
            // CSRF là gì?
            // → Tấn công mà attacker lừa user click link/submit form
            //   trên site khác, nhưng request gửi đến server của ta
            //   kèm cookie session → server tưởng user thật.
            //
            // Tại sao tắt?
            // → Ứng dụng dùng JWT (token trong header, KHÔNG dùng cookie session).
            // → CSRF chỉ nguy hiểm khi dùng cookie-based authentication.
            // → REST API stateless → không cần CSRF protection.
            //
            // ⚠️ Nếu ứng dụng dùng cookie/session → PHẢI BẬT CSRF!
            .csrf(csrf -> csrf.disable())

            // ============================================================
            // 2. SESSION MANAGEMENT — STATELESS
            // ============================================================
            // SessionCreationPolicy.STATELESS nghĩa là:
            // → Spring Security KHÔNG TẠO HttpSession.
            // → KHÔNG lưu SecurityContext trong session.
            // → Mỗi request PHẢI tự xác thực (qua JWT token).
            //
            // So sánh các policy:
            //   ALWAYS    → luôn tạo session
            //   IF_REQUIRED → tạo nếu cần (mặc định)
            //   NEVER     → không tạo, nhưng dùng nếu có sẵn
            //   STATELESS → KHÔNG tạo, KHÔNG dùng ← CHỌN CÁI NÀY cho JWT
            //
            // Lợi ích STATELESS:
            //   ✅ Tiết kiệm bộ nhớ (không lưu session cho mỗi user)
            //   ✅ Dễ scale (load balancer không cần sticky session)
            //   ✅ Phù hợp microservices + mobile app
            //
            // Nhược điểm:
            //   ❌ Không thể dùng session-based features (remember-me, etc.)
            //   ❌ Mỗi request phải gửi token (hơi tốn bandwidth)
            .sessionManagement(session ->
                    session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )

            // ============================================================
            // 3. AUTHORIZATION RULES — QUY TẮC PHÂN QUYỀN
            // ============================================================
            // Quy tắc được kiểm tra TỪ TRÊN XUỐNG DƯỚI.
            // Match đầu tiên sẽ được áp dụng → THỨ TỰ RẤT QUAN TRỌNG!
            //
            // Mẹo nhớ:
            //   → Đặt "permit" (cho phép tất cả) TRƯỚC
            //   → Đặt "restrict" (giới hạn) SAU
            .authorizeHttpRequests(auth -> auth
                // --- REST API ENDPOINTS ---
                // API đăng ký/đăng nhập công khai
                .requestMatchers("/api/auth/**").permitAll()
                
                // API admin yêu cầu quyền ADMIN
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                
                // Các API khác yêu cầu đã đăng nhập (JWT token hợp lệ)
                .requestMatchers("/api/**").authenticated()

                // --- WEB PAGES & STATIC RESOURCES ---
                // Cho phép truy cập tự do các trang Thymeleaf, CSS, JS, ảnh và file CV uploads
                // Xác thực trang web sẽ do JavaScript kiểm tra JWT ở client-side
                .anyRequest().permitAll()
            )

            // ============================================================
            // 4. THÊM JWT FILTER VÀO TRƯỚC UsernamePasswordAuthenticationFilter
            // ============================================================
            // addFilterBefore(A, B) → thêm filter A TRƯỚC filter B.
            //
            // Tại sao trước UsernamePasswordAuthenticationFilter?
            // → UsernamePasswordAuthenticationFilter xử lý form login (username + password).
            // → Ta muốn JWT filter chạy TRƯỚC → nếu có token hợp lệ → xác thực ngay.
            // → Không cần qua UsernamePasswordAuthenticationFilter nữa.
            //
            // Thứ tự filter sau cấu hình:
            //   ... → JwtAuthenticationFilter → UsernamePasswordAuthFilter → ...
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        // Build và trả về SecurityFilterChain
        return http.build();
    }

    /**
     * Bean mã hóa password — BCryptPasswordEncoder.
     *
     * ====================================================================
     * BCrypt là gì?
     * ====================================================================
     * → Thuật toán hash password an toàn nhất hiện nay (cùng với Argon2).
     * → Đặc điểm:
     *   1. ONE-WAY: chỉ hash được, KHÔNG giải mã ngược (không có decrypt).
     *   2. SALT: tự động tạo salt ngẫu nhiên cho mỗi password.
     *      → Cùng password "admin123" → hash ra KẾT QUẢ KHÁC NHAU mỗi lần.
     *      → Ví dụ: $2a$10$N9qo8uLO... và $2a$10$Xb3mG7kZ... đều là "admin123".
     *   3. COST FACTOR: số 10 trong $2a$10$ = 2^10 = 1024 rounds.
     *      → Càng cao → hash càng chậm → brute-force càng khó.
     *      → Mặc định cost = 10 (phù hợp hầu hết ứng dụng).
     *   4. KẾT QUẢ: luôn 60 ký tự, format: $2a$10$<22 ký tự salt><31 ký tự hash>
     *
     * ====================================================================
     * Tại sao KHÔNG dùng MD5 hoặc SHA?
     * ====================================================================
     * → MD5, SHA-1, SHA-256 là hash function NHANH (thiết kế cho data integrity).
     * → Nhanh = attacker brute-force nhanh (hàng tỷ hash/giây trên GPU).
     * → BCrypt CHẬM CÓ CHỦ ĐÍCH → brute-force rất tốn thời gian.
     *
     * ====================================================================
     * So sánh password khi đăng nhập:
     * ====================================================================
     *   1. User gửi password "admin123" (plain text)
     *   2. Lấy hashed password từ DB: "$2a$10$N9qo8uLO..."
     *   3. BCrypt tách salt từ hashed password
     *   4. Hash "admin123" với salt đó → kết quả mới
     *   5. So sánh kết quả mới với hash trong DB
     *   6. Khớp → đúng password | Không khớp → sai password
     *
     * ====================================================================
     * CÂU HỎI PHỎNG VẤN:
     * ====================================================================
     * Q: Tại sao cùng password nhưng hash khác nhau?
     * A: Vì BCrypt tự tạo SALT NGẪU NHIÊN mỗi lần hash.
     *    Salt được embed trong kết quả → khi so sánh, BCrypt tự tách salt ra.
     *
     * Q: Nếu database bị lộ, hacker có password không?
     * A: KHÔNG (nếu dùng BCrypt). Hacker chỉ có hash, không thể giải mã ngược.
     *    Phải brute-force → với BCrypt cost=10, tốn cực kỳ nhiều thời gian.
     *
     * @return BCryptPasswordEncoder instance
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Bean AuthenticationManager — quản lý quá trình xác thực.
     *
     * ====================================================================
     * AuthenticationManager là gì?
     * ====================================================================
     * → Interface trung tâm của Spring Security cho việc XÁC THỰC.
     * → Chỉ có 1 method: authenticate(Authentication) → Authentication
     *
     * → Hoạt động:
     *   1. Nhận Authentication object (chứa credentials — email + password)
     *   2. Delegate cho AuthenticationProvider (mặc định: DaoAuthenticationProvider)
     *   3. AuthenticationProvider dùng:
     *      - UserDetailsService để tìm user trong DB
     *      - PasswordEncoder để so sánh password
     *   4. Nếu thành công → trả về Authentication (đã xác thực, isAuthenticated=true)
     *   5. Nếu thất bại → ném AuthenticationException
     *
     * ====================================================================
     * Tại sao lấy từ AuthenticationConfiguration?
     * ====================================================================
     * → Spring Boot auto-configure AuthenticationManager.
     * → AuthenticationConfiguration chứa AuthenticationManager đã được cấu hình sẵn
     *   với UserDetailsService và PasswordEncoder mà ta đã khai báo.
     * → Ta chỉ cần expose nó dưới dạng @Bean để inject vào AuthService.
     *
     * → Trước đây (Spring Security < 5.7):
     *   @Override
     *   protected void configure(AuthenticationManagerBuilder auth) { ... }
     *   → Đã DEPRECATED!
     *
     * @param authenticationConfiguration Cấu hình authentication do Spring cung cấp
     * @return AuthenticationManager instance
     */
    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration authenticationConfiguration
    ) throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }
}
