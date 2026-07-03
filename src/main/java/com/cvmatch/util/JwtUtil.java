package com.cvmatch.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * Utility class để tạo và xác thực JWT (JSON Web Token).
 *
 * ====================================================================
 * JWT (JSON Web Token) là gì?
 * ====================================================================
 * JWT là một chuẩn mở (RFC 7519) để truyền thông tin an toàn giữa
 * các bên dưới dạng JSON object. JWT được ký số (digitally signed)
 * nên có thể xác minh và tin cậy.
 *
 * Cấu trúc JWT gồm 3 phần, ngăn cách bởi dấu chấm (.):
 *
 *   header.payload.signature
 *
 *   Ví dụ: eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ1c2VyQGVtYWlsLmNvbSJ9.abc123
 *
 * 1. HEADER (Tiêu đề):
 *    → Chứa thuật toán ký (HS256) và loại token (JWT).
 *    → Ví dụ: {"alg": "HS256", "typ": "JWT"}
 *    → Được Base64Url encode.
 *
 * 2. PAYLOAD (Nội dung / Claims):
 *    → Chứa các "claims" — thông tin về user và metadata.
 *    → Claims có 3 loại:
 *       a) Registered claims: sub (subject), iat (issued at), exp (expiration)
 *       b) Public claims: tên chuẩn do IANA định nghĩa
 *       c) Private claims: do ta tự định nghĩa (ví dụ: role, userId)
 *    → Ví dụ: {"sub": "user@email.com", "iat": 1719900000, "exp": 1719986400}
 *    → Được Base64Url encode (KHÔNG mã hóa, ai cũng đọc được!).
 *    → ⚠️ KHÔNG đặt thông tin nhạy cảm (password) trong payload!
 *
 * 3. SIGNATURE (Chữ ký):
 *    → Dùng để XÁC MINH token không bị sửa đổi.
 *    → Công thức: HMACSHA256(base64(header) + "." + base64(payload), secretKey)
 *    → Chỉ server có secret key mới tạo/xác minh được signature.
 *    → Nếu ai đó sửa payload → signature sẽ không khớp → token bị reject.
 *
 * ====================================================================
 * Luồng hoạt động của JWT trong ứng dụng:
 * ====================================================================
 *
 *   1. User đăng nhập → gửi email + password
 *   2. Server xác thực → đúng → tạo JWT token → trả về cho client
 *   3. Client lưu token (localStorage, cookie, etc.)
 *   4. Mỗi request tiếp theo, client gửi token trong header:
 *      Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...
 *   5. Server nhận → xác minh signature + kiểm tra hết hạn
 *   6. Nếu hợp lệ → cho phép truy cập
 *
 * ====================================================================
 * Tại sao dùng HS256 (HMAC-SHA256)?
 * ====================================================================
 * → HS256 = symmetric algorithm (dùng 1 key duy nhất để ký + xác minh).
 * → Đơn giản, nhanh, phù hợp cho ứng dụng monolithic (1 server).
 * → So sánh với RS256 (asymmetric — dùng public/private key pair):
 *    - RS256 phù hợp cho microservices (nhiều service cần xác minh token).
 *    - HS256 phù hợp cho monolithic (1 server tạo + xác minh token).
 *
 * ====================================================================
 * @Component là gì?
 * ====================================================================
 * → Đánh dấu class này là một Spring Bean, được quản lý bởi IoC Container.
 * → Spring tự tạo instance và inject khi cần.
 * → @Component là annotation tổng quát. Các biến thể:
 *    - @Service: cho business logic layer
 *    - @Repository: cho data access layer
 *    - @Controller: cho web layer
 *    - @Component: cho utility/helper class như class này
 *
 * ====================================================================
 * CÂU HỎI PHỎNG VẤN:
 * ====================================================================
 * Q: JWT có thể bị giải mã (decode) không?
 * A: CÓ! Payload chỉ là Base64 encode, ai cũng đọc được.
 *    Signature chỉ đảm bảo KHÔNG BỊ SỬA, không đảm bảo BÍ MẬT.
 *    → Không bao giờ đặt password, credit card, etc. trong JWT!
 *
 * Q: Làm sao để "logout" khi dùng JWT?
 * A: JWT là stateless → server không lưu trạng thái.
 *    Cách 1: Client xóa token khỏi storage (không gửi nữa).
 *    Cách 2: Dùng token blacklist (lưu các token đã bị revoke vào Redis/DB).
 *    Cách 3: Dùng short-lived token + refresh token.
 *
 * Q: JWT vs Session?
 * A: Session: server lưu trạng thái → tốn bộ nhớ, khó scale.
 *    JWT: stateless → dễ scale, phù hợp microservices.
 *    Trade-off: JWT không thể revoke dễ dàng (phải dùng blacklist).
 */
@Component
@Slf4j
public class JwtUtil {

    /**
     * Secret key đọc từ application.yml (app.jwt.secret).
     *
     * @Value là gì?
     * → Inject giá trị từ file cấu hình (application.yml) vào field.
     * → Cú pháp: @Value("${property.path}")
     * → Spring đọc application.yml → tìm key "app.jwt.secret" → gán vào field.
     *
     * ⚠️ Secret key PHẢI đủ dài (>= 256 bits = 32 bytes) cho HS256.
     * → Nếu ngắn quá → WeakKeyException.
     * → Trong production: dùng biến môi trường, KHÔNG hardcode trong yml!
     */
    @Value("${app.jwt.secret}")
    private String secret;

    /**
     * Thời gian token hết hạn (milliseconds), đọc từ application.yml.
     * → 86400000 ms = 24 giờ (cấu hình trong application.yml).
     * → Sau thời gian này, token sẽ bị coi là hết hạn (expired).
     * → User phải đăng nhập lại để lấy token mới.
     */
    @Value("${app.jwt.expiration}")
    private long expiration;

    /**
     * SecretKey object dùng để ký và xác minh JWT.
     *
     * Tại sao không dùng String trực tiếp?
     * → jjwt library (phiên bản mới) yêu cầu SecretKey object.
     * → Keys.hmacShaKeyFor() tạo SecretKey từ byte array.
     * → Đảm bảo key đủ mạnh cho thuật toán HS256.
     */
    private SecretKey signingKey;

    /**
     * @PostConstruct là gì?
     * → Method này được gọi SAU KHI constructor chạy xong
     *   VÀ SAU KHI tất cả dependency injection (@Value) hoàn tất.
     * → Thứ tự: Constructor → @Value injection → @PostConstruct.
     *
     * Tại sao cần @PostConstruct?
     * → Vì @Value inject SAU constructor → trong constructor, 'secret' vẫn null.
     * → @PostConstruct đảm bảo 'secret' đã có giá trị → an toàn để tạo SecretKey.
     *
     * Lifecycle của một Spring Bean:
     *   1. Instantiate (gọi constructor)
     *   2. Populate properties (@Value, @Autowired)
     *   3. @PostConstruct
     *   4. Bean sẵn sàng sử dụng
     *   5. @PreDestroy (trước khi bean bị hủy)
     */
    @PostConstruct
    public void init() {
        // Chuyển secret string → byte array → SecretKey object
        // Keys.hmacShaKeyFor() yêu cầu byte array >= 32 bytes (256 bits) cho HS256
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        log.info("✅ JWT signing key đã được khởi tạo thành công");
    }

    /**
     * Tạo JWT token cho user đã đăng nhập thành công.
     *
     * @param email Email của user (sẽ là "subject" trong JWT payload)
     * @return JWT token string (header.payload.signature)
     *
     * Giải thích từng phần:
     * → subject(email): "sub" claim — ai là chủ của token này
     * → issuedAt(now): "iat" claim — token được tạo lúc nào
     * → expiration(now + expiration): "exp" claim — token hết hạn lúc nào
     * → signWith(signingKey): ký token bằng secret key (HS256 tự động detect từ key type)
     * → compact(): build thành chuỗi JWT hoàn chỉnh
     */
    public String generateToken(String email) {
        Date now = new Date();
        // Thời điểm hết hạn = thời điểm hiện tại + thời gian sống (ms)
        Date expiryDate = new Date(now.getTime() + expiration);

        String token = Jwts.builder()
                // === PAYLOAD (Claims) ===
                .subject(email)             // sub: ai là chủ token (email)
                .issuedAt(now)              // iat: token tạo lúc nào
                .expiration(expiryDate)     // exp: token hết hạn lúc nào
                // === SIGNATURE ===
                .signWith(signingKey)       // Ký bằng secret key (HS256)
                // === BUILD ===
                .compact();                 // Ghép header.payload.signature → String

        log.debug("🔑 Đã tạo JWT token cho email: {}", email);
        return token;
    }

    /**
     * Trích xuất email (subject) từ JWT token.
     *
     * Quá trình:
     * 1. Parse token bằng secret key (xác minh signature)
     * 2. Nếu signature hợp lệ → lấy payload (claims)
     * 3. Trả về "sub" claim (email)
     *
     * Nếu token bị sửa → signature không khớp → ném exception.
     * Nếu token hết hạn → ném ExpiredJwtException.
     *
     * @param token JWT token string
     * @return Email (subject) từ token
     */
    public String extractEmail(String token) {
        // Jwts.parser(): tạo parser để giải mã token
        // verifyWith(signingKey): dùng key để xác minh signature
        // parseSignedClaims(token): parse token → lấy claims (payload)
        // getPayload(): lấy phần payload
        // getSubject(): lấy "sub" claim
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)       // Xác minh signature bằng secret key
                .build()
                .parseSignedClaims(token)     // Parse và validate token
                .getPayload();                // Lấy payload (claims)

        return claims.getSubject();           // Trả về "sub" (email)
    }

    /**
     * Xác thực JWT token có hợp lệ không.
     *
     * Token KHÔNG hợp lệ khi:
     * → Signature không khớp (token bị sửa đổi) → SignatureException
     * → Token hết hạn → ExpiredJwtException
     * → Token không đúng format → MalformedJwtException
     * → Token rỗng hoặc null → IllegalArgumentException
     * → Key không hợp lệ → SecurityException
     *
     * Tại sao dùng try-catch thay vì kiểm tra cụ thể?
     * → Vì Jwts.parser().parse() sẽ tự ném exception tương ứng.
     * → Ta chỉ cần biết: hợp lệ (true) hay không (false).
     * → Log chi tiết lỗi để debug khi cần.
     *
     * @param token JWT token string cần kiểm tra
     * @return true nếu token hợp lệ, false nếu không
     */
    public boolean validateToken(String token) {
        try {
            // Nếu parse thành công → token hợp lệ (signature đúng + chưa hết hạn)
            Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token);
            return true;
        } catch (io.jsonwebtoken.security.SecurityException ex) {
            // Signature không hợp lệ → ai đó đã sửa token
            log.error("❌ JWT signature không hợp lệ: {}", ex.getMessage());
        } catch (io.jsonwebtoken.MalformedJwtException ex) {
            // Token không đúng format JWT (không phải 3 phần ngăn cách bởi dấu chấm)
            log.error("❌ JWT token không đúng format: {}", ex.getMessage());
        } catch (io.jsonwebtoken.ExpiredJwtException ex) {
            // Token đã hết hạn (exp < thời điểm hiện tại)
            log.error("❌ JWT token đã hết hạn: {}", ex.getMessage());
        } catch (io.jsonwebtoken.UnsupportedJwtException ex) {
            // Loại JWT không được hỗ trợ
            log.error("❌ JWT token không được hỗ trợ: {}", ex.getMessage());
        } catch (IllegalArgumentException ex) {
            // Token rỗng hoặc null
            log.error("❌ JWT claims string rỗng: {}", ex.getMessage());
        }
        return false;
    }
}
