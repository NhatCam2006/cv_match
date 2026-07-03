package com.cvmatch.service;

import com.cvmatch.entity.User;
import com.cvmatch.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Service tùy chỉnh để tải thông tin User cho Spring Security.
 *
 * ====================================================================
 * UserDetailsService là gì?
 * ====================================================================
 * → Là một interface CỐT LÕI của Spring Security.
 * → Chỉ có 1 method: loadUserByUsername(String username)
 * → Nhiệm vụ: cho Spring Security biết CÁCH TÌM USER trong hệ thống.
 *
 * Spring Security KHÔNG biết:
 *   - User lưu ở đâu (database? LDAP? file? API bên ngoài?)
 *   - Bảng user tên gì? Cột nào là username? Cột nào là password?
 *   - User có role/quyền gì?
 *
 * → Ta phải implement UserDetailsService để "dạy" Spring Security
 *   cách tìm user trong HỆ THỐNG CỦA TA.
 *
 * ====================================================================
 * Luồng xác thực (Authentication Flow):
 * ====================================================================
 *
 *   1. User gửi request POST /api/auth/login {email, password}
 *
 *   2. AuthController gọi AuthService.login()
 *
 *   3. AuthService gọi AuthenticationManager.authenticate(
 *          new UsernamePasswordAuthenticationToken(email, password)
 *      )
 *
 *   4. AuthenticationManager delegate cho AuthenticationProvider
 *      (mặc định: DaoAuthenticationProvider)
 *
 *   5. DaoAuthenticationProvider gọi:
 *      → UserDetailsService.loadUserByUsername(email)  ← CLASS NÀY!
 *      → Lấy UserDetails (chứa hashed password từ DB)
 *
 *   6. DaoAuthenticationProvider so sánh:
 *      → PasswordEncoder.matches(rawPassword, hashedPassword)
 *      → Nếu khớp → Authentication thành công!
 *      → Nếu không → ném BadCredentialsException
 *
 *   7. Nếu thành công → AuthService tạo JWT token → trả về client
 *
 * ====================================================================
 * UserDetails là gì?
 * ====================================================================
 * → Interface đại diện cho thông tin xác thực của user.
 * → Spring Security KHÔNG dùng Entity User trực tiếp.
 * → Phải chuyển đổi (convert) Entity User → UserDetails.
 *
 * UserDetails chứa:
 *   - username (String)
 *   - password (String — đã hash)
 *   - authorities (Collection<GrantedAuthority> — quyền/role)
 *   - isAccountNonExpired, isAccountNonLocked, isCredentialsNonExpired, isEnabled
 *
 * Ta dùng User.builder() của Spring Security (KHÔNG PHẢI Entity User)
 * để tạo UserDetails một cách nhanh chóng.
 *
 * ====================================================================
 * @RequiredArgsConstructor (Lombok):
 * ====================================================================
 * → Tự tạo constructor với TẤT CẢ field có keyword 'final'.
 * → Equivalent với:
 *
 *   public CustomUserDetailsService(UserRepository userRepository) {
 *       this.userRepository = userRepository;
 *   }
 *
 * → Đây chính là CONSTRUCTOR INJECTION — best practice trong Spring.
 * → Tại sao constructor injection tốt hơn @Autowired trên field?
 *   1. Đảm bảo dependency KHÔNG NULL (bắt buộc truyền vào constructor)
 *   2. Immutable (field là final → không thể thay đổi sau khi tạo)
 *   3. Dễ test (truyền mock object qua constructor)
 *   4. Rõ ràng (nhìn constructor biết class cần gì)
 *
 * ====================================================================
 * CÂU HỎI PHỎNG VẤN:
 * ====================================================================
 * Q: Có bắt buộc phải implement UserDetailsService không?
 * A: KHÔNG bắt buộc nếu dùng InMemoryUserDetailsManager hoặc
 *    JdbcUserDetailsManager (Spring Security cung cấp sẵn).
 *    Nhưng thực tế DỰ ÁN THẬT luôn cần custom → implement interface này.
 *
 * Q: Tại sao method tên "loadUserByUsername" nhưng ta truyền email?
 * A: Spring Security thiết kế tổng quát, gọi là "username".
 *    Trong ứng dụng ta, "username" chính là email.
 *    Ta có thể dùng bất kỳ field nào làm "username" (email, phone, mã NV...).
 *
 * Q: UserDetails và Entity User khác nhau thế nào?
 * A: Entity User = đại diện bảng trong DB (JPA entity).
 *    UserDetails = interface của Spring Security, chứa thông tin xác thực.
 *    Ta phải convert: Entity User → UserDetails.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    /**
     * Repository để truy vấn User từ database.
     * → final + @RequiredArgsConstructor = constructor injection.
     */
    private final UserRepository userRepository;

    /**
     * Tải thông tin User từ database theo email (username).
     *
     * Spring Security gọi method này khi cần xác thực user.
     * → Input: email (Spring Security gọi là "username")
     * → Output: UserDetails chứa thông tin xác thực
     * → Throw: UsernameNotFoundException nếu không tìm thấy user
     *
     * @param email Email của user cần tìm
     * @return UserDetails chứa email, hashed password, và authorities (roles)
     * @throws UsernameNotFoundException Nếu không tìm thấy user với email này
     */
    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        log.debug("🔍 Đang tìm user với email: {}", email);

        // 1. Tìm user trong database theo email
        //    → findByEmail trả về Optional<User>
        //    → orElseThrow: nếu không tìm thấy → ném exception
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> {
                    log.error("❌ Không tìm thấy user với email: {}", email);
                    return new UsernameNotFoundException(
                            "Không tìm thấy user với email: " + email
                    );
                });

        log.debug("✅ Tìm thấy user: {} với role: {}", user.getEmail(), user.getRole());

        // 2. Chuyển đổi Entity User → Spring Security UserDetails
        //
        //    ⚠️ CHÚ Ý: org.springframework.security.core.userdetails.User
        //    KHÁC VỚI com.cvmatch.entity.User (Entity của ta)!
        //
        //    Spring Security User.builder() giúp tạo UserDetails nhanh:
        //    → username: dùng email làm username
        //    → password: password đã hash từ DB (Spring Security sẽ so sánh)
        //    → roles(): tự thêm prefix "ROLE_" + tên role
        //       Ví dụ: roles("ADMIN") → authority = "ROLE_ADMIN"
        //       → Khi dùng hasRole("ADMIN"), Spring tự thêm "ROLE_" prefix
        //       → Khi dùng hasAuthority("ROLE_ADMIN"), phải viết đầy đủ
        return org.springframework.security.core.userdetails.User.builder()
                .username(user.getEmail())
                .password(user.getPassword())
                .roles(user.getRole().name())  // Role.ADMIN → "ROLE_ADMIN"
                .build();
    }
}
