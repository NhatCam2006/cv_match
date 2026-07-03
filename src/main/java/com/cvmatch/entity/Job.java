package com.cvmatch.entity;

import com.cvmatch.enums.JobStatus;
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
 * ENTITY JOB - Thực thể tin tuyển dụng
 * =====================================================
 *
 * 【MÔ HÌNH QUAN HỆ (ER Diagram)】
 *
 *   User (1) ──────→ (N) Job (1) ──────→ (N) MatchResult
 *   (ADMIN tạo Job)      (Job có nhiều kết quả match)
 *
 * Mỗi Job mô tả một vị trí tuyển dụng với:
 * - title: Tiêu đề (VD: "Senior Java Developer")
 * - description: Mô tả chi tiết công việc
 * - requirements: Yêu cầu kỹ năng (AI sẽ dùng để match với CV)
 *
 * 【@Column(columnDefinition = "TEXT")】
 * Mặc định JPA map String → VARCHAR(255) trong DB.
 * Với description và requirements có thể dài hơn 255 ký tự
 * → dùng columnDefinition = "TEXT" để tạo cột TEXT (không giới hạn độ dài).
 *
 * Các columnDefinition phổ biến:
 * - "TEXT": chuỗi dài không giới hạn
 * - "DECIMAL(10,2)": số thập phân
 * - "TIMESTAMP": thời gian
 * - "BOOLEAN DEFAULT true": boolean với giá trị mặc định
 *
 * 【@PreUpdate - TỰ ĐỘNG CẬP NHẬT updatedAt】
 * Khi UPDATE entity, method được gọi tự động → cập nhật updatedAt.
 * → Không cần gọi job.setUpdatedAt(LocalDateTime.now()) trong Service!
 * → Đảm bảo updatedAt luôn chính xác, không bị quên.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "jobs")
public class Job {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Tiêu đề tin tuyển dụng.
     * VD: "Senior Java Developer", "DevOps Engineer"
     */
    @Column(nullable = false)
    private String title;

    /**
     * Mô tả chi tiết công việc.
     * Dùng TEXT vì mô tả có thể rất dài (hàng ngàn ký tự).
     */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    /**
     * Yêu cầu kỹ năng và kinh nghiệm.
     * AI sẽ so sánh nội dung CV với field này để tính điểm match.
     *
     * VD: "Yêu cầu: 3+ năm Java, Spring Boot, PostgreSQL, Docker,
     *      kinh nghiệm microservices, tiếng Anh giao tiếp tốt..."
     */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String requirements;

    /**
     * Trạng thái tin tuyển dụng: ACTIVE hoặc CLOSED.
     * Mặc định: ACTIVE (đang tuyển).
     *
     * @Builder.Default: Khi dùng Builder mà không gọi .status(),
     * Lombok sẽ dùng giá trị default này thay vì null.
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private JobStatus status = JobStatus.ACTIVE;

    /**
     * 【@ManyToOne - Quan hệ Nhiều-1】
     * Nhiều Job có thể được tạo bởi 1 User (ADMIN).
     *
     * @ManyToOne: Bên "MANY" trong quan hệ → Job là bên sở hữu FK.
     *
     * 【@JoinColumn(name = "created_by")】
     * Chỉ định tên cột FK trong bảng jobs.
     *   → Bảng jobs sẽ có cột "created_by" chứa id của User.
     *
     * Nếu không có @JoinColumn, JPA tự đặt tên:
     *   field name + "_" + id field = "createdBy_id" (xấu!)
     *   → Luôn khai báo @JoinColumn để kiểm soát tên cột.
     *
     * 【FETCH TYPE】
     * @ManyToOne mặc định là EAGER:
     *   → Khi load Job, Spring TỰ ĐỘNG load User luôn (1 query JOIN).
     *
     * Có thể đổi thành LAZY:
     *   @ManyToOne(fetch = FetchType.LAZY)
     *   → Chỉ load User khi gọi job.getCreatedBy()
     *
     * ⚠️ LAZY với @ManyToOne có thể gây LazyInitializationException
     * nếu truy cập ngoài transaction (VD: trong Controller sau khi Service trả về).
     * Giải pháp: dùng DTO mapping trong Service (trong transaction).
     *
     * Ở đây giữ EAGER (default) vì:
     * - Khi hiển thị Job, ta LUÔN cần tên người tạo
     * - User object nhỏ, load thêm không tốn nhiều resource
     */
    @ManyToOne
    @JoinColumn(name = "created_by")
    private User createdBy;

    /**
     * Danh sách kết quả match giữa Job này với các CV.
     * Quan hệ 1-N: 1 Job có nhiều MatchResult.
     *
     * mappedBy = "job": tham chiếu đến field "job" trong MatchResult entity.
     * → FK nằm ở bảng match_results (cột job_id), KHÔNG ở bảng jobs.
     */
    @OneToMany(mappedBy = "job")
    @JsonIgnore
    @Builder.Default
    private List<MatchResult> matchResults = new ArrayList<>();

    /**
     * Thời điểm tạo Job. Gán 1 lần khi INSERT, không thay đổi khi UPDATE.
     * updatable = false: Hibernate KHÔNG đưa cột này vào câu UPDATE.
     */
    @Column(nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    /**
     * Thời điểm cập nhật Job lần cuối.
     * Tự động cập nhật bằng @PreUpdate callback.
     * Null khi mới tạo (chưa có update nào).
     */
    private LocalDateTime updatedAt;

    /**
     * 【@PrePersist】
     * Gọi trước khi INSERT entity vào DB.
     * Đảm bảo createdAt có giá trị dù Builder.Default bị bỏ qua.
     */
    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    /**
     * 【@PreUpdate】
     * Gọi tự động TRƯỚC MỖI LẦN UPDATE entity.
     *
     * Quy trình:
     * 1. Service gọi: job.setTitle("New Title")
     * 2. Repository gọi: jobRepository.save(job)
     * 3. Hibernate phát hiện entity DIRTY (có thay đổi)
     * 4. Trước khi gửi UPDATE SQL → gọi @PreUpdate method
     * 5. updatedAt được gán = thời điểm hiện tại
     * 6. Hibernate gửi UPDATE SQL (bao gồm updatedAt mới)
     *
     * → Không cần gọi job.setUpdatedAt() thủ công trong Service!
     * → Đảm bảo updatedAt luôn chính xác, không bị quên.
     *
     * 【Cách khác: Spring Data Auditing】
     * Thay vì @PreUpdate, có thể dùng:
     *   @LastModifiedDate
     *   private LocalDateTime updatedAt;
     *
     * Cần bật: @EnableJpaAuditing trên @Configuration class.
     * → Mạnh hơn vì còn có @CreatedDate, @CreatedBy, @LastModifiedBy.
     */
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
