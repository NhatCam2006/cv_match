package com.cvmatch.entity;

import com.cvmatch.enums.Role;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * =====================================================
 * ENTITY USER - Thực thể người dùng
 * =====================================================
 *
 * 【@Entity LÀ GÌ?】
 * @Entity đánh dấu class này là một JPA Entity = đại diện cho 1 bảng trong DB.
 * Mỗi instance của class = 1 row trong bảng.
 * Mỗi field = 1 column trong bảng.
 *
 * JPA (Java Persistence API) là specification (đặc tả).
 * Hibernate là implementation (triển khai) phổ biến nhất.
 * Spring Data JPA = wrapper đơn giản hóa việc dùng JPA + Hibernate.
 *
 * Hệ thống phân cấp:
 *   Spring Data JPA → JPA Specification → Hibernate (Implementation) → JDBC → Database
 *
 * 【@Table】
 * Chỉ định tên bảng trong DB. Nếu không có @Table, JPA dùng tên class.
 *   @Table(name = "users")  → bảng tên "users"
 *   Không có @Table         → bảng tên "User" (hoặc "user" tùy DB)
 *
 * ⚠️ "user" là reserved keyword trong PostgreSQL → PHẢI đặt tên khác: "users".
 *
 * 【LOMBOK VỚI JPA ENTITY】
 *
 * @Data: tạo getter, setter, toString, equals, hashCode.
 *   ⚠️ CHÚ Ý: @Data trên Entity có thể gây vấn đề:
 *   - toString() gọi lazy-loaded fields → trigger query ngoài ý muốn
 *   - equals/hashCode dùng tất cả fields → so sánh nặng
 *   → Trong production: dùng @Getter @Setter riêng, tự viết equals/hashCode.
 *   → Trong project học tập này: dùng @Data cho đơn giản.
 *
 * @Builder: Builder pattern → tạo object dễ đọc:
 *   User.builder().email("a@b.com").fullName("Test").build()
 *
 * @NoArgsConstructor: JPA/Hibernate BẮT BUỘC cần default constructor (không tham số)
 *   để tạo object khi đọc data từ DB (dùng Reflection).
 *
 * @AllArgsConstructor: @Builder cần constructor đầy đủ để hoạt động.
 *
 * 【CÂU HỎI PHỎNG VẤN】
 * Q: Tại sao JPA entity cần default constructor?
 * A: Hibernate dùng Reflection để tạo instance: Class.newInstance()
 *    → cần constructor không tham số. Có thể là protected (không cần public).
 *
 * Q: @Entity khác @Document (MongoDB) như thế nào?
 * A: @Entity = JPA = SQL databases (MySQL, PostgreSQL)
 *    @Document = Spring Data MongoDB = NoSQL database
 *    → API tương tự nhưng underlying storage khác nhau.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "users")
public class User {

    /**
     * 【@Id】
     * Đánh dấu field này là Primary Key của bảng.
     * Mỗi Entity BẮT BUỘC phải có @Id.
     *
     * 【@GeneratedValue(strategy = GenerationType.IDENTITY)】
     * Chiến lược sinh giá trị tự động cho Primary Key.
     *
     * Có 4 strategies:
     * 1. IDENTITY: DB tự tăng (PostgreSQL SERIAL, MySQL AUTO_INCREMENT)
     *    → Phổ biến nhất, dễ dùng. Mỗi insert = DB tự gán id tiếp theo.
     *
     * 2. SEQUENCE: Dùng sequence của DB (PostgreSQL, Oracle thích hợp)
     *    → Hiệu suất tốt hơn IDENTITY khi batch insert.
     *
     * 3. TABLE: Dùng bảng riêng để quản lý id (portable nhưng chậm)
     *    → Ít dùng vì hiệu suất kém.
     *
     * 4. AUTO: Để Hibernate tự chọn strategy phù hợp với DB.
     *    → Không khuyến khích vì behavior khác nhau trên mỗi DB.
     *
     * ⚠️ Dùng Long (wrapper) thay vì long (primitive):
     * - Khi tạo mới User, id = null (chưa persist) → Hibernate biết đây là entity mới.
     * - Nếu dùng long, id = 0 → Hibernate có thể nhầm với entity có id = 0 trong DB.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 【@Column】
     * Cấu hình chi tiết cho cột trong DB.
     *
     * unique = true: Giá trị không được trùng (UNIQUE constraint)
     *   → 2 user không thể có cùng email.
     *   → DB tự tạo unique index → query findByEmail nhanh.
     *
     * nullable = false: Không cho phép NULL (NOT NULL constraint)
     *   → Insert mà không có email → DB ném lỗi.
     *
     * Nếu không khai báo @Column: JPA dùng default:
     *   - Tên cột = tên field (camelCase → snake_case tự động với Spring Boot)
     *   - nullable = true (cho phép NULL)
     *   - unique = false
     *   - length = 255 (cho String)
     *
     * 【CÂU HỎI PHỎNG VẤN】
     * Q: @Column(unique = true) khác gì với @Table(uniqueConstraints = ...)?
     * A: @Column(unique): constraint trên 1 cột duy nhất
     *    @Table(uniqueConstraints): constraint trên NHIỀU cột (composite unique)
     *    VD: @Table(uniqueConstraints = @UniqueConstraint(columns = {"cv_file_id", "job_id"}))
     */
    @Column(unique = true, nullable = false)
    private String email;

    /**
     * Password đã được hash bằng BCrypt.
     * ⚠️ KHÔNG BAO GIỜ lưu plain text password!
     *
     * BCrypt hash ví dụ: "$2a$10$N9qo8uLOickgx2ZMRZoMye..."
     *   - $2a$: thuật toán BCrypt
     *   - $10$: strength (số vòng lặp = 2^10 = 1024)
     *   - phần còn lại: salt + hash
     *
     * Mỗi lần hash cùng password → kết quả KHÁC nhau (do random salt)
     * → An toàn hơn MD5, SHA (cùng input → cùng output → dễ bị rainbow table).
     */
    @Column(nullable = false)
    private String password;

    @Column(nullable = false)
    private String fullName;

    /**
     * 【@Enumerated(EnumType.STRING)】
     * Cách JPA lưu Enum vào database.
     *
     * Có 2 cách:
     * 1. EnumType.STRING: Lưu tên enum dạng String → "USER", "ADMIN"
     *    ✅ Ưu điểm: Dễ đọc khi query DB, an toàn khi thêm/đổi thứ tự enum
     *    ❌ Nhược điểm: Tốn storage hơn (nhưng không đáng kể)
     *
     * 2. EnumType.ORDINAL (default): Lưu vị trí (0, 1, 2...)
     *    ✅ Ưu điểm: Tốn ít storage
     *    ❌ Nhược điểm: NGUY HIỂM! Nếu thêm enum mới vào giữa, thứ tự bị thay đổi
     *       Ví dụ: USER=0, ADMIN=1 → thêm MODERATOR vào giữa
     *       → USER=0, MODERATOR=1, ADMIN=2 → ADMIN cũ (=1) bị hiểu sai thành MODERATOR!
     *
     * → LUÔN DÙNG EnumType.STRING trong thực tế!
     *
     * 【CÂU HỎI PHỎNG VẤN】
     * Q: Tại sao ORDINAL là default nhưng lại không nên dùng?
     * A: ORDINAL là default vì lý do lịch sử (Java EE cũ, tối ưu storage).
     *    Nhưng nó gây bug khi refactor enum → STRING an toàn hơn nhiều.
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private Role role = Role.USER;

    /**
     * Thời điểm tạo tài khoản. Tự động gán khi tạo mới.
     *
     * 【@Builder.Default】
     * Khi dùng @Builder, nếu không gọi .createdAt(xxx),
     * Lombok sẽ gán null thay vì giá trị default.
     * @Builder.Default báo Lombok: "Dùng giá trị default nếu không set."
     *
     * Cách khác: dùng @PrePersist (xem ở dưới) hoặc @CreatedDate (Spring Data Auditing).
     */
    @Column(nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    /**
     * 【@OneToMany - Quan hệ 1-Nhiều】
     * 1 User có thể upload NHIỀU CvFile.
     *
     * mappedBy = "uploadedBy":
     *   → "uploadedBy" là tên field trong CvFile entity mà giữ reference đến User.
     *   → User là bên "ONE" (bên chủ động đọc), CvFile là bên "MANY" (bên sở hữu FK).
     *   → FK nằm ở bảng cv_files, KHÔNG ở bảng users.
     *
     * 【QUAN HỆ OWNERSHIP (Ai sở hữu FK?)】
     * Trong JPA, bên có @JoinColumn là OWNING SIDE (sở hữu Foreign Key).
     * Bên có mappedBy là INVERSE SIDE (chỉ tham chiếu ngược).
     *
     *   User (INVERSE)          CvFile (OWNING)
     *   ┌─────────────┐        ┌───────────────┐
     *   │ id           │←──────│ uploaded_by(FK)│
     *   │ cvFiles      │       │ ...            │
     *   └─────────────┘        └───────────────┘
     *
     * 【FETCH TYPE: LAZY vs EAGER】
     * @OneToMany mặc định là LAZY (tốt!):
     *   → Khi load User, CHƯA load cvFiles.
     *   → Chỉ load khi gọi user.getCvFiles() (query riêng).
     *   → Tiết kiệm performance!
     *
     * @ManyToOne mặc định là EAGER (cẩn thận!):
     *   → Khi load CvFile, TỰ ĐỘNG load User luôn.
     *   → Có thể gây N+1 problem.
     *
     * 【CÂU HỎI PHỎNG VẤN】
     * Q: N+1 Problem là gì?
     * A: Load 100 CvFile → 1 query lấy 100 CvFile + 100 query lấy User cho mỗi CvFile.
     *    Giải pháp: @EntityGraph, JOIN FETCH, hoặc DTO projection.
     *
     * 【@JsonIgnore】
     * Khi serialize User → JSON (qua Jackson):
     *   User → cvFiles → mỗi CvFile có uploadedBy → lại trỏ về User → LOOP VÔ HẠN!
     *
     * @JsonIgnore: Bỏ qua field này khi serialize → cắt đứt vòng lặp.
     *
     * Cách khác (tốt hơn): Dùng DTO thay vì trả Entity trực tiếp.
     * → Dù đã dùng DTO, vẫn nên có @JsonIgnore phòng khi ai đó vô tình trả Entity.
     *
     * 【cascade và orphanRemoval】
     * cascade = CascadeType.ALL: Mọi thao tác trên User (save, delete) áp dụng lên CvFile.
     *   → Xóa User → xóa luôn CvFile (CASCADE DELETE).
     * orphanRemoval = true: CvFile bị remove khỏi list → tự xóa khỏi DB.
     *
     * ⚠️ Ở đây KHÔNG dùng cascade/orphanRemoval vì:
     *   - Xóa User không nhất thiết xóa CV (có thể cần giữ lại để audit)
     *   - Quản lý CvFile qua CvFileRepository riêng, không qua User.
     */
    @OneToMany(mappedBy = "uploadedBy")
    @JsonIgnore
    @Builder.Default
    private List<CvFile> cvFiles = new ArrayList<>();

    /**
     * Danh sách Job mà User (ADMIN) đã tạo.
     * Chỉ có ADMIN mới tạo Job → logic kiểm tra ở Service layer.
     *
     * mappedBy = "createdBy" → tham chiếu đến field "createdBy" trong Job entity.
     */
    @OneToMany(mappedBy = "createdBy")
    @JsonIgnore
    @Builder.Default
    private List<Job> jobs = new ArrayList<>();

    /**
     * 【@PrePersist - JPA Lifecycle Callback】
     * Method được gọi TỰ ĐỘNG trước khi Hibernate persist (INSERT) entity vào DB.
     *
     * Các lifecycle callback khác:
     * - @PrePersist: trước INSERT
     * - @PostPersist: sau INSERT
     * - @PreUpdate: trước UPDATE
     * - @PostUpdate: sau UPDATE
     * - @PreRemove: trước DELETE
     * - @PostRemove: sau DELETE
     * - @PostLoad: sau khi đọc từ DB
     *
     * Ở đây: đảm bảo createdAt luôn có giá trị khi tạo mới,
     * kể cả khi @Builder.Default bị bỏ qua.
     */
    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
