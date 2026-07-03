package com.cvmatch.service;

import com.cvmatch.dto.request.JobCreateRequest;
import com.cvmatch.dto.request.JobUpdateRequest;
import com.cvmatch.dto.response.JobResponse;
import com.cvmatch.entity.Job;
import com.cvmatch.entity.User;
import com.cvmatch.enums.JobStatus;
import com.cvmatch.repository.JobRepository;
import com.cvmatch.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Service quản lý nghiệp vụ liên quan đến Job (tin tuyển dụng).
 *
 * ====================================================================
 * @Transactional(readOnly = true) trên CLASS LEVEL
 * ====================================================================
 * → Đặt @Transactional trên class = áp dụng cho TẤT CẢ method trong class.
 * → readOnly = true: tối ưu cho method ĐỌC dữ liệu (SELECT).
 *
 * Tại sao readOnly = true tối ưu hơn?
 *   1. Hibernate KHÔNG cần "dirty checking" (không kiểm tra entity thay đổi)
 *   2. Hibernate KHÔNG cần snapshot entity ban đầu (tiết kiệm bộ nhớ)
 *   3. Database có thể tối ưu query (một số DB dùng read replica)
 *   4. Nếu cố tình save/update → Spring ném TransactionException
 *
 * ====================================================================
 * @Transactional trên METHOD LEVEL → override class level
 * ====================================================================
 * → Các method CẦN GHI dữ liệu (create, update, delete):
 *   Thêm @Transactional (không có readOnly) để override.
 * → Method-level @Transactional có ĐỘ ƯU TIÊN CAO HƠN class-level.
 *
 * Ví dụ:
 *   @Transactional(readOnly = true)  ← class level (cho tất cả method)
 *   class JobService {
 *       @Transactional                ← method level (override cho method này)
 *       public void createJob() {}    → readOnly = false (mặc định)
 *
 *       public List<Job> getAll() {}  → readOnly = true (kế thừa từ class)
 *   }
 *
 * ====================================================================
 * Câu hỏi phỏng vấn thường gặp:
 * ====================================================================
 * Q: @Transactional hoạt động như thế nào?
 * A: Spring tạo Proxy (AOP) bao quanh class/method.
 *    Khi gọi method:
 *    1. Proxy bắt đầu transaction (BEGIN)
 *    2. Thực thi method gốc
 *    3. Nếu thành công → COMMIT
 *    4. Nếu exception → ROLLBACK
 *
 * Q: @Transactional chỉ rollback khi nào?
 * A: Mặc định chỉ rollback với RuntimeException và Error.
 *    Checked exception (Exception) → KHÔNG rollback!
 *    Muốn rollback checked exception: @Transactional(rollbackFor = Exception.class)
 *
 * Q: Gọi method @Transactional từ CÙNG class có hoạt động không?
 * A: KHÔNG! Vì Spring dùng Proxy — self-invocation không đi qua proxy.
 *    → Phải gọi từ class KHÁC mới có transaction.
 *    Đây là "gotcha" rất phổ biến!
 */
@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JobService {

    private final JobRepository jobRepository;
    private final UserRepository userRepository;

    /**
     * Lấy tất cả jobs với phân trang (pagination).
     *
     * ====================================================================
     * Pageable là gì?
     * ====================================================================
     * → Interface đại diện cho thông tin phân trang: page, size, sort.
     * → Spring MVC tự tạo Pageable từ query params:
     *     GET /api/jobs?page=0&size=10&sort=createdAt,desc
     *     → Pageable { page=0, size=10, sort=createdAt DESC }
     *
     * → Page<T> là kết quả trả về, chứa:
     *   - content: danh sách items trên trang hiện tại
     *   - totalElements: tổng số items
     *   - totalPages: tổng số trang
     *   - number: trang hiện tại (0-indexed)
     *   - size: số items mỗi trang
     *
     * Tại sao phải phân trang?
     * → Nếu có 10,000 jobs mà trả hết → chậm, tốn bộ nhớ, UI lag.
     * → Phân trang: mỗi lần trả 10-20 items → nhanh, tiết kiệm tài nguyên.
     *
     * @param pageable Thông tin phân trang (page, size, sort)
     * @return Page<JobResponse> — trang dữ liệu job đã chuyển sang DTO
     */
    public Page<JobResponse> getAllJobs(Pageable pageable) {
        log.info("Lấy danh sách jobs, trang: {}, kích thước: {}", pageable.getPageNumber(), pageable.getPageSize());

        /*
         * Page.map(): chuyển đổi từng phần tử trong Page.
         * → jobRepository.findAll(pageable) trả về Page<Job> (entity)
         * → .map(this::mapToResponse) chuyển thành Page<JobResponse> (DTO)
         *
         * this::mapToResponse là Method Reference — cú pháp gọn của:
         *   .map(job -> mapToResponse(job))
         */
        return jobRepository.findAll(pageable)
                .map(this::mapToResponse);
    }

    /**
     * Lấy danh sách jobs đang ACTIVE (đang tuyển).
     *
     * ====================================================================
     * Stream API — xử lý dữ liệu theo kiểu functional
     * ====================================================================
     * → .stream(): chuyển List thành Stream (luồng dữ liệu)
     * → .map(): biến đổi từng phần tử (Job → JobResponse)
     * → .collect(Collectors.toList()): gom kết quả thành List
     *
     * Luồng xử lý:
     *   [Job1, Job2, Job3]  ← List<Job> từ DB
     *        ↓ .stream()
     *   Job1 → Job2 → Job3  ← Stream<Job>
     *        ↓ .map(mapToResponse)
     *   JobResponse1 → JobResponse2 → JobResponse3  ← Stream<JobResponse>
     *        ↓ .collect()
     *   [JobResponse1, JobResponse2, JobResponse3]  ← List<JobResponse>
     */
    public List<JobResponse> getActiveJobs() {
        log.info("Lấy danh sách jobs đang active");
        return jobRepository.findByStatus(JobStatus.ACTIVE)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Lấy chi tiết một job theo ID.
     *
     * @param id ID của job cần tìm
     * @return JobResponse — thông tin job dạng DTO
     * @throws RuntimeException nếu không tìm thấy job
     */
    public JobResponse getJobById(Long id) {
        log.info("Lấy chi tiết job ID: {}", id);
        Job job = jobRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy job với ID: " + id));
        return mapToResponse(job);
    }

    /**
     * Tạo job mới — chỉ ADMIN mới được gọi.
     *
     * ====================================================================
     * @Transactional (không có readOnly) — override class level
     * ====================================================================
     * → Method này CẦN GHI dữ liệu (INSERT) → không thể dùng readOnly.
     * → @Transactional trên method sẽ OVERRIDE @Transactional(readOnly=true) trên class.
     *
     * ====================================================================
     * Entity Builder Pattern
     * ====================================================================
     * → Job.builder() tạo object Job theo Builder pattern (từ Lombok @Builder).
     * → Builder giúp code dễ đọc hơn so với constructor nhiều tham số:
     *
     *   // KHÔNG NÊN — khó biết tham số nào là gì:
     *   new Job("Dev", "Mô tả...", "Yêu cầu...", user, ACTIVE);
     *
     *   // NÊN — rõ ràng, dễ đọc:
     *   Job.builder()
     *      .title("Dev")
     *      .description("Mô tả...")
     *      .requirements("Yêu cầu...")
     *      .createdBy(user)
     *      .status(ACTIVE)
     *      .build();
     *
     * @param request DTO chứa thông tin job cần tạo
     * @param userEmail Email của user đang đăng nhập (lấy từ JWT token)
     * @return JobResponse — thông tin job vừa tạo
     */
    @Transactional
    public JobResponse createJob(JobCreateRequest request, String userEmail) {
        log.info("Tạo job mới bởi user: {}", userEmail);

        // Bước 1: Tìm user từ email (lấy từ JWT token → SecurityContext)
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy user: " + userEmail));

        // Bước 2: Tạo Job entity từ request DTO (Builder pattern)
        Job job = Job.builder()
                .title(request.getTitle())
                .description(request.getDescription())
                .requirements(request.getRequirements())
                .status(JobStatus.ACTIVE)        // Job mới tạo → mặc định ACTIVE
                .createdBy(user)                  // Ai tạo job này
                .build();

        // Bước 3: Lưu vào database
        // save() → Hibernate thực hiện INSERT INTO jobs (...)
        // Sau khi save, job.getId() sẽ có giá trị (auto-generated)
        Job savedJob = jobRepository.save(job);
        log.info("Đã tạo job ID: {}, tiêu đề: {}", savedJob.getId(), savedJob.getTitle());

        // Bước 4: Chuyển entity → DTO response
        return mapToResponse(savedJob);
    }

    /**
     * Cập nhật thông tin job — chỉ cập nhật các field KHÔNG NULL.
     *
     * ====================================================================
     * Partial Update Pattern (cập nhật từng phần)
     * ====================================================================
     * → Trong REST API, PUT = cập nhật toàn bộ, PATCH = cập nhật từng phần.
     * → Ở đây dùng PUT nhưng áp dụng partial update (chỉ update field có giá trị).
     *
     * Tại sao kiểm tra null trước khi update?
     * → Client gửi JSON: { "title": "New Title" } (không gửi description)
     * → Jackson parse: request.getTitle() = "New Title", request.getDescription() = null
     * → Nếu KHÔNG kiểm tra null → description sẽ bị set thành null → MẤT DỮ LIỆU!
     * → Kiểm tra null → chỉ update title, description giữ nguyên ✅
     *
     * @param id ID của job cần cập nhật
     * @param request DTO chứa các field cần cập nhật (field null = không cập nhật)
     * @return JobResponse — thông tin job sau khi cập nhật
     */
    @Transactional
    public JobResponse updateJob(Long id, JobUpdateRequest request) {
        log.info("Cập nhật job ID: {}", id);

        // Tìm job hiện tại trong DB
        Job job = jobRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy job với ID: " + id));

        // Chỉ cập nhật field KHÔNG NULL (partial update)
        if (request.getTitle() != null) {
            job.setTitle(request.getTitle());
        }
        if (request.getDescription() != null) {
            job.setDescription(request.getDescription());
        }
        if (request.getRequirements() != null) {
            job.setRequirements(request.getRequirements());
        }

        /*
         * ====================================================================
         * Dirty Checking — Hibernate tự phát hiện thay đổi
         * ====================================================================
         * → Trong @Transactional, Hibernate theo dõi entity đã load từ DB.
         * → Khi transaction kết thúc (COMMIT), Hibernate so sánh entity hiện tại
         *   với snapshot ban đầu → tự phát hiện thay đổi → tạo UPDATE query.
         *
         * → Thực ra KHÔNG CẦN gọi save() ở đây!
         *   Nhưng gọi save() cho rõ ràng và dễ hiểu hơn cho người mới.
         *
         * Câu hỏi phỏng vấn:
         * Q: Có cần gọi save() khi update entity trong @Transactional?
         * A: KHÔNG bắt buộc! Hibernate tự detect thay đổi (dirty checking).
         *    Nhưng gọi save() cũng không sai — nó gọi merge() nếu entity đã có ID.
         */
        Job updatedJob = jobRepository.save(job);
        log.info("Đã cập nhật job ID: {}", updatedJob.getId());

        return mapToResponse(updatedJob);
    }

    /**
     * Xóa job theo ID.
     *
     * Lưu ý: Trong production thực tế, thường dùng "soft delete":
     * → Thêm field "deleted = true" thay vì xóa hoàn toàn (hard delete).
     * → Tránh mất dữ liệu và các vấn đề foreign key.
     *
     * @param id ID của job cần xóa
     */
    @Transactional
    public void deleteJob(Long id) {
        log.info("Xóa job ID: {}", id);

        Job job = jobRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy job với ID: " + id));

        // deleteById(id) cũng được, nhưng findById trước để kiểm tra tồn tại
        // và log thông tin trước khi xóa.
        jobRepository.delete(job);
        log.info("Đã xóa job ID: {}, tiêu đề: {}", id, job.getTitle());
    }

    /**
     * Toggle trạng thái job: ACTIVE ↔ CLOSED.
     *
     * ====================================================================
     * Toggle Pattern — chuyển đổi trạng thái qua lại
     * ====================================================================
     * → Thay vì tạo 2 endpoint (activate, deactivate), chỉ cần 1 endpoint toggle.
     * → Frontend gọi PATCH /api/jobs/{id}/status → tự động đảo trạng thái.
     * → Dùng ternary operator: condition ? valueIfTrue : valueIfFalse
     *
     * @param id ID của job cần toggle
     * @return JobResponse — thông tin job sau khi toggle
     */
    @Transactional
    public JobResponse toggleJobStatus(Long id) {
        log.info("Toggle trạng thái job ID: {}", id);

        Job job = jobRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy job với ID: " + id));

        // Toggle: nếu ACTIVE → CLOSED, nếu CLOSED → ACTIVE
        JobStatus newStatus = (job.getStatus() == JobStatus.ACTIVE) ? JobStatus.CLOSED : JobStatus.ACTIVE;
        job.setStatus(newStatus);

        Job updatedJob = jobRepository.save(job);
        log.info("Đã toggle job ID: {} → trạng thái mới: {}", id, newStatus);

        return mapToResponse(updatedJob);
    }

    // ====================================================================
    // PRIVATE HELPER METHOD
    // ====================================================================

    /**
     * Chuyển đổi Job entity → JobResponse DTO.
     *
     * ====================================================================
     * Tại sao cần chuyển Entity → DTO?
     * ====================================================================
     * 1. BẢNM MẬT: Entity có thể chứa field nhạy cảm (password, internal ID)
     *    → DTO chỉ chứa thông tin cần thiết cho client.
     *
     * 2. TÁCH BIỆT: Entity gắn liền với database schema.
     *    → Nếu trả Entity trực tiếp → thay đổi DB = thay đổi API = client bị break.
     *    → DTO là "hợp đồng API" — ổn định, không phụ thuộc DB.
     *
     * 3. LINH HOẠT: DTO có thể gộp/tách/tính toán thêm dữ liệu.
     *    → Ví dụ: entity.getCreatedBy().getFullName() → dto.setCreatedByName(...)
     *
     * Trong project lớn, nên dùng thư viện mapping:
     * → MapStruct (compile-time, nhanh nhất)
     * → ModelMapper (runtime, dễ dùng nhưng chậm hơn)
     *
     * @param job Job entity từ database
     * @return JobResponse DTO cho client
     */
    private JobResponse mapToResponse(Job job) {
        return JobResponse.builder()
                .id(job.getId())
                .title(job.getTitle())
                .description(job.getDescription())
                .requirements(job.getRequirements())
                .status(job.getStatus().name())
                .createdByName(job.getCreatedBy() != null ? job.getCreatedBy().getFullName() : null)
                .createdAt(job.getCreatedAt())
                .updatedAt(job.getUpdatedAt())
                .build();
    }
}
