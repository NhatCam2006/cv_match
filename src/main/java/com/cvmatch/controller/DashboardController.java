package com.cvmatch.controller;

import com.cvmatch.dto.response.ApiResponse;
import com.cvmatch.dto.response.DashboardStatsResponse;
import com.cvmatch.dto.response.MatchResultResponse;
import com.cvmatch.service.DashboardService;
import com.cvmatch.service.MatchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller cho Admin Dashboard — chỉ ADMIN mới truy cập được.
 *
 * ====================================================================
 * @PreAuthorize("hasRole('ADMIN')") trên CLASS LEVEL
 * ====================================================================
 * → Khác với @PreAuthorize trên METHOD level:
 *   - Method level: chỉ áp dụng cho 1 method cụ thể.
 *   - Class level: áp dụng cho TẤT CẢ method trong class.
 *
 * → Kết quả: mọi endpoint trong DashboardController đều yêu cầu role ADMIN.
 * → KHÔNG CẦN thêm @PreAuthorize trên từng method nữa!
 *
 * Ưu điểm class-level security:
 * 1. DRY (Don't Repeat Yourself): không lặp @PreAuthorize trên mỗi method.
 * 2. An toàn: nếu thêm method mới, tự động được bảo vệ (không quên).
 * 3. Rõ ràng: nhìn vào class là biết "cần ADMIN để truy cập".
 *
 * Lưu ý: Method-level @PreAuthorize OVERRIDE class-level.
 * → Nếu muốn 1 method KHÔNG cần ADMIN: thêm @PreAuthorize("permitAll()").
 * → Nhưng thường không nên — nếu cần public endpoint, đặt ở controller khác.
 *
 * ====================================================================
 * Dashboard API Design — Best Practices
 * ====================================================================
 *
 * 1. Tách riêng endpoint cho admin (path: /api/admin/...) vs user (path: /api/...).
 *    → Dễ quản lý quyền truy cập.
 *    → Dễ cấu hình firewall/proxy (block /api/admin cho public network).
 *
 * 2. Dashboard endpoint nên:
 *    → Trả dữ liệu tổng hợp (aggregate) — KHÔNG trả raw data lớn.
 *    → Có caching (tránh query DB mỗi lần load dashboard).
 *    → Hỗ trợ filter/sort cho danh sách (phân trang, search, filter by date...).
 *
 * 3. Endpoint thường thấy trong Dashboard:
 *    → GET /api/admin/stats           → thống kê tổng quan
 *    → GET /api/admin/candidates      → danh sách ứng viên (có phân trang)
 *    → GET /api/admin/recent-activity → hoạt động gần đây
 *    → GET /api/admin/charts/...      → dữ liệu cho biểu đồ
 *
 * ====================================================================
 * Cần gì để @PreAuthorize hoạt động?
 * ====================================================================
 * 1. SecurityConfig phải có @EnableMethodSecurity:
 *
 *    @Configuration
 *    @EnableMethodSecurity    ← BẮT BUỘC (Spring Boot 3.x)
 *    public class SecurityConfig { ... }
 *
 *    (Spring Boot 2.x: @EnableGlobalMethodSecurity(prePostEnabled = true))
 *
 * 2. User phải có role "ROLE_ADMIN" trong Authentication:
 *    → JWT token chứa roles → JwtFilter extract → set vào SecurityContext.
 *    → hasRole('ADMIN') kiểm tra authority "ROLE_ADMIN".
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Slf4j
public class DashboardController {

    private final DashboardService dashboardService;
    private final MatchService matchService;

    /**
     * GET /api/admin/stats — Lấy thống kê tổng quan.
     *
     * Response mẫu:
     * {
     *   "success": true,
     *   "message": "Lấy thống kê thành công",
     *   "data": {
     *     "totalCvs": 150,
     *     "totalJobs": 12,
     *     "totalMatches": 145,
     *     "processedCvs": 140,
     *     "pendingCvs": 10,
     *     "averageScore": 72.35
     *   }
     * }
     *
     * Dashboard frontend sẽ hiển thị:
     * → Cards: Total CVs, Total Jobs, Total Matches
     * → Chart: Processed vs Pending CVs
     * → Number: Average Score
     */
    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<DashboardStatsResponse>> getStats() {
        log.info("GET /api/admin/stats");

        DashboardStatsResponse stats = dashboardService.getStats();

        return ResponseEntity.ok(
                ApiResponse.<DashboardStatsResponse>builder()
                        .success(true)
                        .message("Lấy thống kê thành công")
                        .data(stats)
                        .build()
        );
    }

    /**
     * GET /api/admin/candidates — Danh sách ứng viên theo job (có phân trang).
     *
     * ====================================================================
     * @RequestParam + Pageable — Kết hợp filter và phân trang
     * ====================================================================
     *
     * Request mẫu:
     *   GET /api/admin/candidates?jobId=5&page=0&size=10&sort=score,desc
     *
     * Spring tự parse:
     *   → @RequestParam("jobId") Long jobId = 5
     *   → Pageable { page=0, size=10, sort=score DESC }
     *
     * Kết quả: trang đầu tiên, 10 ứng viên, sắp xếp theo điểm cao → thấp.
     *
     * ====================================================================
     * @RequestParam — Nhận tham số từ query string
     * ====================================================================
     * URL: /api/admin/candidates?jobId=5
     * → @RequestParam("jobId") Long jobId = 5
     *
     * Các option của @RequestParam:
     *   required: true (mặc định) → bắt buộc phải có, thiếu → 400 Bad Request
     *   defaultValue: giá trị mặc định nếu client không gửi
     *
     * Ví dụ: @RequestParam(required = false, defaultValue = "0") Integer page
     *
     * So sánh @PathVariable vs @RequestParam:
     *   @PathVariable → /api/jobs/5           → xác định resource cụ thể
     *   @RequestParam → /api/jobs?status=ACTIVE → filter/search/pagination
     *
     * Quy tắc ngón tay cái:
     *   → ID, slug → @PathVariable (bắt buộc, là phần của URL)
     *   → Filter, sort, page → @RequestParam (tùy chọn, là query params)
     *
     * @param jobId ID của job cần lấy danh sách ứng viên
     * @param pageable Thông tin phân trang (page, size, sort)
     * @return Page<MatchResultResponse> — trang kết quả matching, sorted by score desc
     */
    @GetMapping("/candidates")
    public ResponseEntity<ApiResponse<Page<MatchResultResponse>>> getCandidates(
            @RequestParam("jobId") Long jobId,
            @PageableDefault(size = 10, sort = "score",
                    direction = org.springframework.data.domain.Sort.Direction.DESC)
            Pageable pageable) {

        log.info("GET /api/admin/candidates — jobId: {}, page: {}, size: {}",
                jobId, pageable.getPageNumber(), pageable.getPageSize());

        Page<MatchResultResponse> candidates = matchService.getMatchResultsByJob(jobId, pageable);

        return ResponseEntity.ok(
                ApiResponse.<Page<MatchResultResponse>>builder()
                        .success(true)
                        .message("Lấy danh sách ứng viên thành công")
                        .data(candidates)
                        .build()
        );
    }
}
