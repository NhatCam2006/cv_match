package com.cvmatch.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.File;

/**
 * Cấu hình Web MVC.
 *
 * ====================================================================
 * WebMvcConfigurer là gì?
 * ====================================================================
 * → Interface cung cấp các phương thức để cấu hình Spring MVC (CORS, Resource Handlers, Interceptors...).
 *
 * Trong project này, chúng ta cần cấu hình:
 * 1. Resource Handler: Để cho phép truy cập trực tiếp các file PDF đã upload từ trình duyệt.
 *    Ví dụ: Admin click vào link CV → Trình duyệt mở file PDF tại địa chỉ http://localhost:8080/uploads/cv/filename.pdf
 *
 * 2. Lưu ý bảo mật:
 *    → Cho phép truy cập file tĩnh trực tiếp qua HTTP có thể gặp rủi ro nếu file chứa mã độc.
 *    → Trong thực tế, nên lưu file trên Cloud Storage (S3, Cloudinary) và trả về signed URL.
 *    → Hoặc viết một controller riêng đọc file và trả về stream, phân quyền trước khi đọc.
 *    → Ở đây, để đơn giản và tập trung vào Spring Boot core, ta cấu hình Resource Handler trỏ vào folder local.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${app.upload.dir}")
    private String uploadDir;

    /**
     * Cấu hình Resource Handlers để phục vụ file từ thư mục uploads.
     *
     * Luồng hoạt động:
     * 1. Request có URL dạng `/uploads/**` đi vào app.
     * 2. Spring MVC nhận diện registry này.
     * 3. Thay vì đi vào Controller, Spring tự tìm file tương ứng trong thư mục `uploads/cv/`.
     * 4. Trả file về cho client với Content-Type phù hợp (ví dụ: application/pdf).
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Lấy đường dẫn tuyệt đối của thư mục upload để cấu hình chính xác
        File file = new File(uploadDir);
        String absolutePath = file.getAbsolutePath();

        /*
         * Cấu hình map URL /uploads/** vào đường dẫn file:// trên disk.
         * Phải kết thúc bằng "/" (hoặc "\\" trên Windows) để Spring hiểu là thư mục.
         */
        String resourceLocation = "file:" + absolutePath + File.separator;

        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(resourceLocation);
    }
}
