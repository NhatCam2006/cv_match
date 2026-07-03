package com.cvmatch.controller;

import com.cvmatch.dto.request.JobCreateRequest;
import com.cvmatch.dto.request.JobUpdateRequest;
import com.cvmatch.dto.response.ApiResponse;
import com.cvmatch.dto.response.JobResponse;
import com.cvmatch.service.JobService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller quản lý các API endpoint cho Job (tin tuyển dụng).
 *
 * ====================================================================
 * @RestController = @Controller + @ResponseBody
 * ====================================================================
 * → @Controller: đánh dấu class là MVC controller (xử lý HTTP request).
 * → @ResponseBody: trả về dữ liệu trực tiếp (JSON) thay vì tên view (HTML).
 * → Kết hợp = @RestController: chuyên cho REST API (trả JSON).
 *
 * So sánh:
 *   @Controller      → return "home"  → Spring tìm file home.html (Thymeleaf)
 *   @RestController   → return object  → Spring convert thành JSON (Jackson)
 *
 * ====================================================================
 * @RequestMapping("/api/jobs")
 * ====================================================================
 * → Đặt base path cho TẤT CẢ endpoint trong controller này.
 * → Mọi method sẽ có prefix "/api/jobs":
 *     GET  /api/jobs        → getAllJobs()
 *     GET  /api/jobs/1      → getJobById(1)
 *     POST /api/jobs        → createJob()
 *
 * REST API Naming Convention:
 * → Dùng DANH TỪ số nhiều: /api/jobs (không phải /api/job)
 * → Dùng HTTP method để thể hiện hành động (không dùng verb trong URL):
 *     ✅ GET    /api/jobs     (lấy danh sách)
 *     ✅ POST   /api/jobs     (tạo mới)
 *     ❌ GET    /api/getJobs  (KHÔNG nên dùng verb)
 *     ❌ POST   /api/createJob (KHÔNG nên dùng verb)
 *
 * ====================================================================
 * REST API — HTTP Method Convention
 * ====================================================================
 * GET     → Lấy dữ liệu (idempotent — gọi nhiều lần kết quả giống nhau)
 * POST    → Tạo mới dữ liệu (NOT idempotent — mỗi lần gọi tạo 1 bản ghi mới)
 * PUT     → Cập nhật toàn bộ (idempotent)
 * PATCH   → Cập nhật một phần (idempotent)
 * DELETE  → Xóa dữ liệu (idempotent)
 *
 * Câu hỏi phỏng vấn:
 * Q: PUT khác PATCH như thế nào?
 * A: PUT: gửi TOÀN BỘ object → replace hoàn toàn.
 *    PATCH: gửi CHỈ CÁC FIELD cần thay đổi → partial update.
 *    Ví dụ: Job có title, description, salary.
 *    PUT:   { "title": "New", "description": "...", "salary": "..." } ← phải gửi hết
 *    PATCH: { "title": "New" } ← chỉ gửi field cần thay đổi
 */
@RestController
@RequestMapping("/api/jobs")
@RequiredArgsConstructor
@Slf4j
public class JobController {

    /**
     * Inject JobService — tầng business logic.
     *
     * Controller KHÔNG nên chứa business logic!
     * Controller chỉ làm 3 việc:
     *   1. Nhận request (parse params, validate)
     *   2. Gọi Service xử lý
     *   3. Trả response
     */
    private final JobService jobService;

    /**
     * GET /api/jobs — Lấy danh sách jobs có phân trang.
     *
     * ====================================================================
     * Pageable — Spring tự tạo từ query parameters
     * ====================================================================
     * Spring MVC có PageableHandlerMethodArgumentResolver:
     * → Tự đọc query params và tạo Pageable object.
     *
     * Request mẫu:
     *   GET /api/jobs?page=0&size=10&sort=createdAt,desc
     *
     * → Pageable sẽ có:
     *   - page = 0 (trang đầu tiên, 0-indexed)
     *   - size = 10 (10 items mỗi trang)
     *   - sort = createdAt DESC (sắp xếp theo ngày tạo, mới nhất trước)
     *
     * @PageableDefault: giá trị mặc định nếu client không gửi params:
     *   → page = 0, size = 10, sort by "createdAt" descending.
     *
     * Câu hỏi phỏng vấn:
     * Q: Làm sao Spring tạo Pageable từ query params?
     * A: Spring đăng ký PageableHandlerMethodArgumentResolver.
     *    Khi thấy tham số kiểu Pageable → tự parse từ ?page=&size=&sort=.
     *    Đây là một trong nhiều ArgumentResolver mà Spring cung cấp.
     */
    @GetMapping
    public ResponseEntity<ApiResponse<Page<JobResponse>>> getAllJobs(
            @PageableDefault(size = 10, sort = "createdAt",
                    direction = org.springframework.data.domain.Sort.Direction.DESC)
            Pageable pageable) {

        log.info("GET /api/jobs — page: {}, size: {}", pageable.getPageNumber(), pageable.getPageSize());

        Page<JobResponse> jobs = jobService.getAllJobs(pageable);

        return ResponseEntity.ok(
                ApiResponse.<Page<JobResponse>>builder()
                        .success(true)
                        .message("Lấy danh sách jobs thành công")
                        .data(jobs)
                        .build()
        );
    }

    /**
     * GET /api/jobs/active — Lấy jobs đang ACTIVE.
     *
     * Endpoint này dành cho người dùng (ứng viên) — chỉ thấy jobs đang tuyển.
     * Khác với getAllJobs() trả cả ACTIVE và CLOSED (dành cho admin).
     */
    @GetMapping("/active")
    public ResponseEntity<ApiResponse<List<JobResponse>>> getActiveJobs() {
        log.info("GET /api/jobs/active");

        List<JobResponse> jobs = jobService.getActiveJobs();

        return ResponseEntity.ok(
                ApiResponse.<List<JobResponse>>builder()
                        .success(true)
                        .message("Lấy danh sách jobs active thành công")
                        .data(jobs)
                        .build()
        );
    }

    /**
     * GET /api/jobs/{id} — Lấy chi tiết một job.
     *
     * ====================================================================
     * @PathVariable — Lấy giá trị từ URL path
     * ====================================================================
     * URL pattern:  /api/jobs/{id}
     * Request:      GET /api/jobs/5
     * → @PathVariable Long id = 5
     *
     * So sánh @PathVariable vs @RequestParam:
     *   @PathVariable: lấy từ URL path    → /api/jobs/5
     *   @RequestParam: lấy từ query string → /api/jobs?id=5
     *
     * Khi nào dùng cái nào?
     *   @PathVariable: khi xác định TÀI NGUYÊN cụ thể → /api/jobs/{id}
     *   @RequestParam: khi LỌC/SEARCH → /api/jobs?status=ACTIVE&sort=title
     */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<JobResponse>> getJobById(@PathVariable Long id) {
        log.info("GET /api/jobs/{}", id);

        JobResponse job = jobService.getJobById(id);

        return ResponseEntity.ok(
                ApiResponse.<JobResponse>builder()
                        .success(true)
                        .message("Lấy chi tiết job thành công")
                        .data(job)
                        .build()
        );
    }

    /**
     * POST /api/jobs — Tạo job mới (chỉ ADMIN).
     *
     * ====================================================================
     * @PreAuthorize("hasRole('ADMIN')") — Method-Level Security
     * ====================================================================
     * → Kiểm tra quyền TRƯỚC khi method được thực thi.
     * → Nếu user không có role ADMIN → Spring ném AccessDeniedException → 403 Forbidden.
     *
     * Hoạt động:
     * 1. Request đến → Spring Security filter chain xác thực JWT → tạo Authentication
     * 2. Authentication chứa: username (email), roles (ADMIN/USER)
     * 3. @PreAuthorize kiểm tra roles: có ADMIN không?
     * 4. Có → cho phép gọi method. Không → 403 Forbidden.
     *
     * Lưu ý: hasRole('ADMIN') tự thêm prefix "ROLE_" → kiểm tra "ROLE_ADMIN".
     * → Trong DB/JWT, role phải lưu là "ROLE_ADMIN" hoặc cấu hình để Spring thêm prefix.
     *
     * Để @PreAuthorize hoạt động, cần:
     * → @EnableMethodSecurity trong Security Config (Spring Boot 3.x)
     * → hoặc @EnableGlobalMethodSecurity(prePostEnabled = true) (Spring Boot 2.x)
     *
     * ====================================================================
     * @Valid — Kích hoạt Bean Validation
     * ====================================================================
     * → Kiểm tra các constraint trong DTO: @NotBlank, @Size, @Email, @NotNull...
     * → Nếu validation fail → Spring ném MethodArgumentNotValidException → 400 Bad Request.
     *
     * Ví dụ: JobCreateRequest có @NotBlank trên title:
     *   { "title": "" }  → @Valid bắt lỗi → 400 "title không được để trống"
     *   { "title": "Dev" } → OK
     *
     * ====================================================================
     * Authentication — Lấy thông tin user đang đăng nhập
     * ====================================================================
     * → Spring MVC tự inject Authentication object vào method parameter.
     * → Authentication chứa thông tin user từ JWT token:
     *   - getName(): email/username
     *   - getAuthorities(): danh sách roles
     *
     * Cách khác để lấy current user (KHÔNG khuyến khích — khó test):
     *   SecurityContextHolder.getContext().getAuthentication().getName()
     *
     * Dùng parameter Authentication tốt hơn vì:
     * → Dễ mock trong unit test
     * → Code rõ ràng, dễ đọc
     * → Tuân thủ Dependency Injection principle
     */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<JobResponse>> createJob(
            @Valid @RequestBody JobCreateRequest request,
            Authentication authentication) {

        // authentication.getName() trả về email (được set khi tạo JWT token)
        String userEmail = authentication.getName();
        log.info("POST /api/jobs — tạo bởi: {}", userEmail);

        JobResponse job = jobService.createJob(request, userEmail);

        /*
         * ResponseEntity.status(HttpStatus.CREATED):
         * → Trả HTTP 201 Created (thay vì 200 OK).
         * → REST convention: POST thành công → 201 CREATED.
         * → Các status code quan trọng:
         *     200 OK          → request thành công
         *     201 Created     → tạo resource mới thành công
         *     204 No Content  → thành công nhưng không có body (delete)
         *     400 Bad Request → input không hợp lệ
         *     401 Unauthorized → chưa đăng nhập
         *     403 Forbidden   → không có quyền
         *     404 Not Found   → không tìm thấy resource
         *     500 Internal Server Error → lỗi server
         */
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.<JobResponse>builder()
                        .success(true)
                        .message("Tạo job thành công")
                        .data(job)
                        .build()
        );
    }

    /**
     * PUT /api/jobs/{id} — Cập nhật job (chỉ ADMIN).
     *
     * PUT = cập nhật resource hiện có.
     * → Client gửi các field cần cập nhật.
     * → Service chỉ update field không null (partial update pattern).
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<JobResponse>> updateJob(
            @PathVariable Long id,
            @Valid @RequestBody JobUpdateRequest request) {

        log.info("PUT /api/jobs/{}", id);

        JobResponse job = jobService.updateJob(id, request);

        return ResponseEntity.ok(
                ApiResponse.<JobResponse>builder()
                        .success(true)
                        .message("Cập nhật job thành công")
                        .data(job)
                        .build()
        );
    }

    /**
     * DELETE /api/jobs/{id} — Xóa job (chỉ ADMIN).
     *
     * REST convention cho DELETE:
     * → Trả 200 OK với message, hoặc 204 No Content (không có body).
     * → Ở đây trả 200 OK với ApiResponse để client biết kết quả.
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteJob(@PathVariable Long id) {
        log.info("DELETE /api/jobs/{}", id);

        jobService.deleteJob(id);

        /*
         * ApiResponse<Void>: generic type là Void vì DELETE không trả data.
         * → data field sẽ là null.
         */
        return ResponseEntity.ok(
                ApiResponse.<Void>builder()
                        .success(true)
                        .message("Xóa job thành công")
                        .build()
        );
    }

    /**
     * PATCH /api/jobs/{id}/status — Toggle trạng thái ACTIVE ↔ CLOSED (chỉ ADMIN).
     *
     * ====================================================================
     * PATCH method — Cập nhật một phần resource
     * ====================================================================
     * → PATCH khác PUT: chỉ cập nhật MỘT PHẦN của resource.
     * → Ở đây: chỉ thay đổi "status" field, không đụng gì khác.
     * → URL: /api/jobs/{id}/status — cho biết đang thao tác trên "status" của job.
     *
     * Tại sao dùng PATCH thay vì PUT?
     * → Ngữ nghĩa chính xác hơn: chỉ thay đổi status, không phải toàn bộ job.
     * → Client không cần gửi body (toggle tự động).
     */
    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<JobResponse>> toggleJobStatus(@PathVariable Long id) {
        log.info("PATCH /api/jobs/{}/status — toggle trạng thái", id);

        JobResponse job = jobService.toggleJobStatus(id);

        return ResponseEntity.ok(
                ApiResponse.<JobResponse>builder()
                        .success(true)
                        .message("Toggle trạng thái job thành công")
                        .data(job)
                        .build()
        );
    }
}
