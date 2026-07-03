package com.cvmatch.config;

import com.cvmatch.service.CustomUserDetailsService;
import com.cvmatch.util.JwtUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Filter xác thực JWT — chạy TRƯỚC mọi request đến controller.
 *
 * ====================================================================
 * Filter trong Spring Security là gì?
 * ====================================================================
 * → Spring Security hoạt động dựa trên FILTER CHAIN (chuỗi bộ lọc).
 * → Mỗi HTTP request phải đi qua một chuỗi filter TRƯỚC KHI đến controller:
 *
 *   Client Request
 *       ↓
 *   [Filter 1: CORS]
 *       ↓
 *   [Filter 2: CSRF]
 *       ↓
 *   [Filter 3: JwtAuthenticationFilter]  ← FILTER CỦA TA!
 *       ↓
 *   [Filter 4: UsernamePasswordAuthenticationFilter]
 *       ↓
 *   [Filter 5: ExceptionTranslationFilter]
 *       ↓
 *   [Filter 6: AuthorizationFilter]
 *       ↓
 *   DispatcherServlet → Controller
 *
 * → Ta thêm JwtAuthenticationFilter VÀO TRƯỚC UsernamePasswordAuthenticationFilter.
 * → Mục đích: kiểm tra JWT token trước khi Spring Security kiểm tra username/password.
 *
 * ====================================================================
 * OncePerRequestFilter là gì?
 * ====================================================================
 * → Đảm bảo filter này CHỈ CHẠY 1 LẦN cho mỗi request.
 * → Tại sao cần? Vì trong một số trường hợp (forward, include),
 *   một request có thể đi qua filter chain NHIỀU LẦN.
 * → OncePerRequestFilter đánh dấu request đã qua filter → không chạy lại.
 *
 * So sánh:
 *   - GenericFilterBean: có thể chạy nhiều lần / request
 *   - OncePerRequestFilter: đảm bảo chỉ 1 lần / request ← NÊN DÙNG
 *
 * ====================================================================
 * Luồng xác thực JWT (Authentication Flow) — CHI TIẾT:
 * ====================================================================
 *
 *   1. Client gửi request với header:
 *      Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWI...
 *
 *   2. Filter lấy header "Authorization"
 *
 *   3. Kiểm tra header bắt đầu bằng "Bearer "?
 *      → Không? → Bỏ qua, tiếp tục filter chain (request không xác thực)
 *
 *   4. Cắt bỏ "Bearer " → lấy token string
 *
 *   5. Validate token (kiểm tra signature + hạn):
 *      → Không hợp lệ? → Bỏ qua, tiếp tục filter chain
 *
 *   6. Trích xuất email từ token (subject claim)
 *
 *   7. Kiểm tra SecurityContext đã có authentication chưa?
 *      → Đã có? → Bỏ qua (ai đó đã xác thực trước đó)
 *
 *   8. Load UserDetails từ database (qua CustomUserDetailsService)
 *
 *   9. Tạo Authentication object:
 *      UsernamePasswordAuthenticationToken(userDetails, null, authorities)
 *
 *  10. Đặt Authentication vào SecurityContextHolder
 *      → Từ đây, Spring Security coi user là "đã đăng nhập"
 *
 *  11. Tiếp tục filter chain → request đến controller
 *
 * ====================================================================
 * SecurityContextHolder là gì?
 * ====================================================================
 * → Là nơi Spring Security lưu trữ thông tin xác thực của user hiện tại.
 * → Sử dụng ThreadLocal: mỗi thread (mỗi request) có SecurityContext riêng.
 * → Bất kỳ đâu trong code, bạn có thể lấy thông tin user hiện tại:
 *
 *   Authentication auth = SecurityContextHolder.getContext().getAuthentication();
 *   String email = auth.getName();  // email của user đang đăng nhập
 *
 * → Khi request kết thúc, SecurityContext tự động được dọn dẹp.
 *
 * ====================================================================
 * CÂU HỎI PHỎNG VẤN:
 * ====================================================================
 * Q: Tại sao không block request nếu JWT không hợp lệ?
 * A: Vì một số endpoint cho phép truy cập anonymous (ví dụ: /api/auth/login).
 *    → Nếu block ở filter → không ai đăng nhập được!
 *    → Ta chỉ "không xác thực" → để AuthorizationFilter phía sau quyết định.
 *    → Nếu endpoint yêu cầu authenticated → AuthorizationFilter sẽ trả 403.
 *
 * Q: OncePerRequestFilter vs GenericFilterBean?
 * A: OncePerRequestFilter đảm bảo chạy đúng 1 lần / request.
 *    GenericFilterBean có thể chạy nhiều lần nếu có forward/include.
 *    → Luôn dùng OncePerRequestFilter cho authentication filter.
 *
 * Q: Tại sao credential là null trong AuthenticationToken?
 * A: Vì ta đã xác thực bằng JWT rồi (không cần password nữa).
 *    → Truyền null để tránh lưu password trong memory.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    /** Utility class để xác thực và trích xuất thông tin từ JWT token. */
    private final JwtUtil jwtUtil;

    /** Service để load UserDetails từ database. */
    private final CustomUserDetailsService customUserDetailsService;

    /**
     * Xử lý logic xác thực JWT cho MỖI request.
     *
     * Method này được gọi tự động bởi Spring Security filter chain.
     * → Không bao giờ gọi method này trực tiếp!
     *
     * @param request  HTTP request đến
     * @param response HTTP response trả về
     * @param filterChain Chuỗi filter tiếp theo (phải gọi doFilter để tiếp tục)
     */
    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        try {
            // ========================================================
            // BƯỚC 1: Lấy JWT token từ Authorization header
            // ========================================================
            // Header format: "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9..."
            String jwt = getJwtFromRequest(request);

            // ========================================================
            // BƯỚC 2: Validate token VÀ set authentication
            // ========================================================
            // Chỉ xử lý nếu:
            //   - Token tồn tại (không null, không rỗng)
            //   - Token hợp lệ (signature đúng + chưa hết hạn)
            if (StringUtils.hasText(jwt) && jwtUtil.validateToken(jwt)) {

                // BƯỚC 3: Trích xuất email từ token (subject claim)
                String email = jwtUtil.extractEmail(jwt);
                log.debug("🔑 JWT hợp lệ cho email: {}", email);

                // BƯỚC 4: Kiểm tra SecurityContext chưa có authentication
                // → Nếu đã có → ai đó đã xác thực trước đó → bỏ qua
                if (SecurityContextHolder.getContext().getAuthentication() == null) {

                    // BƯỚC 5: Load thông tin user từ database
                    // → Lấy UserDetails (email, hashed password, roles)
                    // → Cần load từ DB để đảm bảo user vẫn tồn tại và role chưa thay đổi
                    UserDetails userDetails = customUserDetailsService.loadUserByUsername(email);

                    // BƯỚC 6: Tạo Authentication object
                    //
                    // UsernamePasswordAuthenticationToken có 2 constructor:
                    //   (principal, credentials) → CHƯA xác thực (isAuthenticated = false)
                    //   (principal, credentials, authorities) → ĐÃ xác thực (isAuthenticated = true)
                    //
                    // Ta dùng constructor 3 tham số (đã xác thực):
                    //   - principal: userDetails (thông tin user)
                    //   - credentials: null (không cần password vì đã xác thực bằng JWT)
                    //   - authorities: roles/quyền của user
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(
                                    userDetails,        // principal — thông tin user
                                    null,               // credentials — null vì đã xác thực bằng JWT
                                    userDetails.getAuthorities()  // authorities — roles (ROLE_USER, ROLE_ADMIN)
                            );

                    // Thêm thông tin chi tiết của request (IP address, session ID, etc.)
                    // → Hữu ích cho audit logging (ghi nhật ký)
                    authentication.setDetails(
                            new WebAuthenticationDetailsSource().buildDetails(request)
                    );

                    // BƯỚC 7: Đặt Authentication vào SecurityContext
                    // → Từ đây, Spring Security coi user là "ĐÃ ĐĂNG NHẬP"
                    // → Bất kỳ đâu trong code đều có thể lấy thông tin user
                    SecurityContextHolder.getContext().setAuthentication(authentication);

                    log.debug("✅ Đã xác thực user: {} với roles: {}",
                            email, userDetails.getAuthorities());
                }
            }
        } catch (Exception ex) {
            // ========================================================
            // XỬ LÝ LỖI: KHÔNG block request!
            // ========================================================
            // Nếu có lỗi (token hỏng, DB lỗi...) → chỉ log, KHÔNG throw exception.
            // → Request tiếp tục KHÔNG được xác thực (anonymous).
            // → AuthorizationFilter phía sau sẽ quyết định cho phép hay từ chối.
            // → Nếu endpoint yêu cầu authenticated → trả 401/403.
            // → Nếu endpoint cho phép anonymous → request vẫn được xử lý bình thường.
            log.error("❌ Không thể xác thực JWT: {}", ex.getMessage());
        }

        // ========================================================
        // BƯỚC 8: LUÔN tiếp tục filter chain!
        // ========================================================
        // filterChain.doFilter() chuyển request sang filter tiếp theo.
        // ⚠️ PHẢI gọi dòng này! Nếu không → request bị "treo" → client không nhận response.
        filterChain.doFilter(request, response);
    }

    /**
     * Trích xuất JWT token từ Authorization header.
     *
     * Format header chuẩn: "Bearer <token>"
     * → "Bearer " (7 ký tự) + token string
     * → Cắt 7 ký tự đầu để lấy token.
     *
     * Tại sao lại có prefix "Bearer"?
     * → Đây là quy chuẩn OAuth 2.0 (RFC 6750).
     * → "Bearer" nghĩa là "người mang token" — ai có token là có quyền.
     * → Có nhiều loại auth scheme khác: Basic, Digest, API Key, etc.
     * → Prefix giúp server biết loại authentication nào đang được dùng.
     *
     * @param request HTTP request
     * @return JWT token string, hoặc null nếu không có
     */
    private String getJwtFromRequest(HttpServletRequest request) {
        // Lấy giá trị header "Authorization"
        String bearerToken = request.getHeader("Authorization");

        // Kiểm tra header có giá trị VÀ bắt đầu bằng "Bearer "
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            // Cắt bỏ "Bearer " (7 ký tự) → lấy token
            return bearerToken.substring(7);
        }

        // Không có Authorization header hoặc không phải Bearer token
        return null;
    }
}
