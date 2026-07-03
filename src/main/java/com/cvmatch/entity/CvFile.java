package com.cvmatch.entity;

import com.cvmatch.enums.CvStatus;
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
 * ENTITY CV FILE - Thực thể file CV được upload
 * =====================================================
 *
 * 【MỤC ĐÍCH】
 * Lưu thông tin metadata (siêu dữ liệu) của file CV.
 * File thực tế lưu trên ổ đĩa server (file system), KHÔNG lưu trong DB.
 * Entity này chỉ lưu: tên file, đường dẫn, kích thước, trạng thái xử lý.
 *
 * 【TẠI SAO KHÔNG LƯU FILE TRONG DB?】
 * - File PDF/Word có thể hàng MB → DB sẽ phình to, chậm
 * - DB tối ưu cho structured data (text, number), không phải binary
 * - File trên disk: dễ backup, CDN cache, đọc nhanh
 * - Thực tế: dùng AWS S3, Google Cloud Storage, hoặc local file system
 *
 * 【CÁCH LƯU TRỮ FILE TRONG THỰC TẾ】
 *
 *   Client upload file
 *        │
 *        ▼
 *   Server nhận file (MultipartFile)
 *        │
 *        ├─→ Lưu file vào /uploads/cv/abc123.pdf (file system)
 *        │
 *        └─→ Lưu metadata vào DB:
 *              fileName: "abc123.pdf" (tên đã hash)
 *              originalName: "NguyenVanA_CV.pdf" (tên gốc)
 *              filePath: "/uploads/cv/abc123.pdf"
 *              fileSize: 204800 (bytes)
 *
 * 【fileName vs originalName】
 * - originalName: Tên file user upload ("NguyenVanA_CV.pdf")
 *   → Hiển thị cho user xem
 * - fileName: Tên file trên server ("550e8400-e29b-41d4-a716-446655440000.pdf")
 *   → UUID đảm bảo không trùng tên, tránh path traversal attack
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "cv_files")
public class CvFile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Tên file đã rename trên server (thường là UUID + extension).
     * VD: "550e8400-e29b-41d4-a716-446655440000.pdf"
     * → Đảm bảo tên file unique, an toàn.
     */
    @Column(nullable = false)
    private String fileName;

    /**
     * Tên file gốc mà user upload.
     * VD: "NguyenVanA_CV.pdf"
     * → Hiển thị cho user, KHÔNG dùng làm đường dẫn file.
     */
    @Column(nullable = false)
    private String originalName;

    /**
     * Đường dẫn tuyệt đối đến file trên server.
     * VD: "/data/uploads/cv/550e8400-e29b.pdf"
     *
     * ⚠️ Trong production:
     * - Nếu dùng Cloud Storage (S3): lưu object key hoặc URL
     * - Nếu dùng local: lưu relative path + config base directory
     */
    @Column(nullable = false)
    private String filePath;

    /**
     * Kích thước file tính bằng bytes.
     * Dùng Long vì file lớn có thể > 2GB (vượt Integer.MAX_VALUE = ~2.1 tỷ).
     * Thực tế CV thường < 10MB, nhưng Long là best practice.
     */
    private Long fileSize;

    /**
     * Người upload CV.
     * Quan hệ N-1: Nhiều CvFile thuộc về 1 User.
     *
     * @JoinColumn(name = "uploaded_by"):
     *   → Tạo cột "uploaded_by" trong bảng cv_files
     *   → Cột này chứa id của User đã upload
     *
     * Đây là OWNING SIDE (bên sở hữu FK):
     *   - CvFile có @JoinColumn → sở hữu FK
     *   - User có @OneToMany(mappedBy) → chỉ tham chiếu ngược
     */
    @ManyToOne
    @JoinColumn(name = "uploaded_by")
    private User uploadedBy;

    /**
     * Job mà ứng viên ứng tuyển bằng CV này.
     */
    @ManyToOne
    @JoinColumn(name = "job_id")
    private Job job;

    /**
     * Trạng thái xử lý CV: PENDING → PROCESSED hoặc FAILED.
     * Mặc định: PENDING (chờ AI xử lý).
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private CvStatus status = CvStatus.PENDING;

    /**
     * Thời điểm upload file.
     */
    @Column(nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime uploadedAt = LocalDateTime.now();

    /**
     * Danh sách kết quả match của CV này với các Job.
     * Quan hệ 1-N: 1 CvFile có thể match với nhiều Job.
     *
     * @JsonIgnore: Cắt vòng lặp serialize:
     *   CvFile → matchResults → MatchResult.cvFile → lại CvFile → LOOP!
     */
    @OneToMany(mappedBy = "cvFile")
    @JsonIgnore
    @Builder.Default
    private List<MatchResult> matchResults = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        if (uploadedAt == null) {
            uploadedAt = LocalDateTime.now();
        }
    }
}
