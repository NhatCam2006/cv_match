package com.cvmatch.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Controller để phục vụ các trang HTML (Thymeleaf template).
 *
 * ====================================================================
 * @Controller vs @RestController
 * ====================================================================
 * → @Controller: Trả về tên của view template (HTML file). Spring Boot tự động tìm
 *   file này trong thư mục `src/main/resources/templates/` với đuôi `.html`.
 *   Ví dụ: return "auth/login" → tìm file "templates/auth/login.html".
 *
 * → @RestController: Trả về dữ liệu thô (JSON/XML). Spring MVC tự động serialize
 *   đối tượng Java thành JSON thông qua Jackson.
 *
 * ====================================================================
 * Luồng hoạt động của Hybrid Approach (Thymeleaf + JWT):
 * ====================================================================
 * 1. User truy cập URL trang web (ví dụ: `/admin/dashboard`).
 * 2. PageController nhận request, không cần xác thực ở server (hoặc cho phép mọi người truy cập).
 *    Nó trả về khung trang HTML (chứa cấu trúc, CSS, JS).
 * 3. Trang HTML load lên trình duyệt.
 * 4. File JavaScript (`dashboard.js`) chạy:
 *    a. Kiểm tra JWT token trong `localStorage`.
 *    b. Nếu không có token → redirect về trang `/login`.
 *    c. Nếu có token → gửi AJAX request (fetch/axios) lên REST API `/api/admin/stats` với Header `Authorization: Bearer <token>`.
 *    d. Nhận JSON trả về và dùng JavaScript để vẽ dữ liệu vào DOM (vẽ bảng, vẽ biểu đồ).
 */
@Controller
public class PageController {

    /**
     * Mặc định truy cập root `/` sẽ chuyển hướng đến `/login`.
     */
    @GetMapping("/")
    public String index() {
        return "redirect:/login";
    }

    /**
     * Hiển thị trang đăng nhập.
     */
    @GetMapping("/login")
    public String loginPage() {
        return "auth/login";
    }

    /**
     * Hiển thị trang đăng ký.
     */
    @GetMapping("/register")
    public String registerPage() {
        return "auth/register";
    }

    /**
     * Hiển thị giao diện của Ứng viên (User) - Nộp CV.
     */
    @GetMapping("/user/upload")
    public String userUploadPage() {
        return "user/upload";
    }

    /**
     * Hiển thị danh sách kết quả lọc CV của Ứng viên.
     */
    @GetMapping("/user/results")
    public String userResultsPage() {
        return "user/results";
    }

    /**
     * Hiển thị Dashboard Thống kê của Admin.
     */
    @GetMapping("/admin/dashboard")
    public String adminDashboardPage() {
        return "admin/dashboard";
    }

    /**
     * Quản lý danh sách Job Description (JD) của Admin.
     */
    @GetMapping("/admin/jobs")
    public String adminJobsPage() {
        return "admin/jobs";
    }

    /**
     * Tạo mới Job Description (JD).
     */
    @GetMapping("/admin/jobs/new")
    public String adminJobFormPage() {
        return "admin/job-form";
    }

    /**
     * Xem danh sách các CV ứng tuyển và điểm so khớp tương ứng cho một Job.
     */
    @GetMapping("/admin/candidates")
    public String adminCandidatesPage() {
        return "admin/candidates";
    }
}
