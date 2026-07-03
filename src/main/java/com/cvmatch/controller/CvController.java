package com.cvmatch.controller;

import com.cvmatch.dto.response.ApiResponse;
import com.cvmatch.dto.response.CvFileResponse;
import com.cvmatch.dto.response.MatchResultResponse;
import com.cvmatch.service.CvService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * REST Controller quản lý API upload CV và xem kết quả.
 *
 * ====================================================================
 * @RequestMapping("/api/cv") — Base path cho tất cả endpoint
 * ====================================================================
 * → POST /api/cv/upload  → upload CV
 * → GET  /api/cv/my-files → lấy CV của user
 * → GET  /api/cv/{id}/results → lấy kết quả matching
 *
 * ====================================================================
 * File Upload trong Spring Boot — Kiến thức quan trọng
 * ====================================================================
 *
 * 1. CLIENT gửi request dạng "multipart/form-data" (không phải JSON):
 *    → HTML: <form enctype="multipart/form-data">
 *    → JavaScript: new FormData() + fetch/axios
 *    → Postman: Body → form-data → chọn File
 *
 * 2. Spring nhận file qua MultipartFile:
 *    → @RequestParam("file") MultipartFile file
 *    → Hoặc @RequestPart("file") MultipartFile file
 *
 * 3. Cấu hình kích thước file trong application.yml:
 *    spring:
 *      servlet:
 *        multipart:
 *          max-file-size: 5MB        → kích thước tối đa 1 file
 *          max-request-size: 5MB     → kích thước tối đa toàn bộ request
 *
 * So sánh @RequestParam vs @RequestPart:
 *   @RequestParam: dùng cho form-data đơn giản (file + text fields)
 *   @RequestPart: dùng khi có JSON part trong multipart (ít phổ biến)
 *   Trong hầu hết trường hợp, dùng @RequestParam cho file upload.
 *
 * ====================================================================
 * @RequestParam vs @RequestBody — KHI NÀO DÙNG CÁI NÀO?
 * ====================================================================
 * @RequestBody: nhận JSON body → dùng cho tạo/cập nhật dữ liệu
 *   POST /api/jobs
 *   Content-Type: application/json
 *   { "title": "Dev", "description": "..." }
 *
 * @RequestParam: nhận form-data hoặc query params → dùng cho file upload + tham số
 *   POST /api/cv/upload
 *   Content-Type: multipart/form-data
 *   file: [binary data]
 *   jobId: 5
 *
 * QUAN TRỌNG: KHÔNG THỂ dùng @RequestBody cho file upload!
 *   → @RequestBody chỉ nhận JSON/XML (text-based).
 *   → File upload phải dùng multipart/form-data → @RequestParam hoặc @RequestPart.
 */
@RestController
@RequestMapping("/api/cv")
@RequiredArgsConstructor
@Slf4j
public class CvController {

    private final CvService cvService;

    /**
     * POST /api/cv/upload — Upload CV file (PDF).
     *
     * ====================================================================
     * MultipartFile — Nhận file từ HTTP request
     * ====================================================================
     * → @RequestParam("file") MultipartFile file:
     *   - "file": tên field trong form-data (client phải gửi đúng tên này)
     *   - MultipartFile: interface đại diện cho file upload
     *
     * → @RequestParam("jobId") Long jobId:
     *   - Nhận thêm tham số text từ form-data
     *   - Client gửi: file=<PDF>, jobId=5
     *
     * Client gửi request thế nào?
     *
     * HTML Form:
     *   <form method="POST" action="/api/cv/upload" enctype="multipart/form-data">
     *     <input type="file" name="file" accept=".pdf">
     *     <input type="hidden" name="jobId" value="5">
     *     <button type="submit">Upload</button>
     *   </form>
     *
     * JavaScript (fetch):
     *   const formData = new FormData();
     *   formData.append('file', fileInput.files[0]);
     *   formData.append('jobId', 5);
     *   fetch('/api/cv/upload', { method: 'POST', body: formData });
     *
     * cURL:
     *   curl -X POST http://localhost:8080/api/cv/upload \
     *     -F "file=@cv.pdf" \
     *     -F "jobId=5" \
     *     -H "Authorization: Bearer <token>"
     *
     * ====================================================================
     * Authentication — Lấy email user đang đăng nhập
     * ====================================================================
     * → Spring tự inject Authentication từ SecurityContext.
     * → authentication.getName() trả về email (set khi tạo JWT).
     * → Mỗi user chỉ upload CV cho CHÍNH MÌNH.
     */
    @PostMapping("/upload")
    public ResponseEntity<ApiResponse<CvFileResponse>> uploadCv(
            @RequestParam("file") MultipartFile file,
            @RequestParam("jobId") Long jobId,
            Authentication authentication) {

        String userEmail = authentication.getName();
        log.info("POST /api/cv/upload — file: {}, jobId: {}, user: {}",
                file.getOriginalFilename(), jobId, userEmail);

        CvFileResponse cvFileResponse = cvService.uploadCv(file, jobId, userEmail);

        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.<CvFileResponse>builder()
                        .success(true)
                        .message("Upload CV thành công")
                        .data(cvFileResponse)
                        .build()
        );
    }

    /**
     * GET /api/cv/my-files — Lấy danh sách CV đã upload của user hiện tại.
     *
     * → User chỉ thấy CV của CHÍNH MÌNH (data-level authorization).
     * → Không cần @PreAuthorize vì logic kiểm tra quyền trong Service layer.
     *
     * ====================================================================
     * Cách lấy user hiện tại — 2 cách phổ biến
     * ====================================================================
     *
     * Cách 1: Parameter Authentication (KHUYẾN KHÍCH ✅)
     *   @GetMapping("/my-files")
     *   public ResponseEntity<?> getMyFiles(Authentication auth) {
     *       String email = auth.getName();
     *   }
     *   → Ưu: dễ mock trong unit test, code rõ ràng
     *
     * Cách 2: SecurityContextHolder (KHÔNG KHUYẾN KHÍCH ❌)
     *   String email = SecurityContextHolder.getContext()
     *       .getAuthentication().getName();
     *   → Nhược: static method, khó mock, khó test
     *   → Dùng khi KHÔNG thể inject Authentication (ví dụ: trong utility class)
     */
    @GetMapping("/my-files")
    public ResponseEntity<ApiResponse<List<CvFileResponse>>> getMyCvFiles(Authentication authentication) {
        String userEmail = authentication.getName();
        log.info("GET /api/cv/my-files — user: {}", userEmail);

        List<CvFileResponse> cvFiles = cvService.getMyCvFiles(userEmail);

        return ResponseEntity.ok(
                ApiResponse.<List<CvFileResponse>>builder()
                        .success(true)
                        .message("Lấy danh sách CV thành công")
                        .data(cvFiles)
                        .build()
        );
    }

    /**
     * GET /api/cv/{cvFileId}/results — Lấy kết quả matching của 1 CV cụ thể.
     *
     * ====================================================================
     * @PathVariable — Lấy giá trị từ URL path
     * ====================================================================
     * URL:     /api/cv/{cvFileId}/results
     * Request: GET /api/cv/3/results
     * → @PathVariable Long cvFileId = 3
     *
     * Khi nào dùng @PathVariable?
     * → Khi URL xác định TÀI NGUYÊN cụ thể (resource identifier).
     * → /api/cv/3/results → "kết quả matching của CV số 3"
     *
     * Nested Resource URL Pattern:
     * → /api/cv/{cvFileId}/results
     * → Đọc: "results" là sub-resource của "cv/{cvFileId}"
     * → RESTful convention: resource/{id}/sub-resource
     */
    @GetMapping("/{cvFileId}/results")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<MatchResultResponse>>> getCvResults(
            @PathVariable Long cvFileId,
            Authentication authentication) {

        String userEmail = authentication.getName();
        log.info("GET /api/cv/{}/results — user: {}", cvFileId, userEmail);

        List<MatchResultResponse> results = cvService.getCvResults(cvFileId, userEmail);

        return ResponseEntity.ok(
                ApiResponse.<List<MatchResultResponse>>builder()
                        .success(true)
                        .message("Lấy kết quả matching thành công")
                        .data(results)
                        .build()
        );
    }
}
