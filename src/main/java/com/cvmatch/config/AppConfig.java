package com.cvmatch.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/**
 * Cấu hình chung của ứng dụng — khai báo các Bean thủ công.
 *
 * ====================================================================
 * @Configuration là gì?
 * ====================================================================
 * → Đánh dấu class này là "nguồn cấu hình" (config class).
 * → Spring sẽ đọc class này khi khởi động và thực thi các @Bean method.
 * → Kết quả trả về từ @Bean method sẽ được đưa vào IoC Container.
 *
 * ====================================================================
 * @Bean là gì?
 * ====================================================================
 * → Đánh dấu 1 method: "trả về object cần Spring quản lý".
 * → Spring gọi method này 1 lần duy nhất (singleton mặc định).
 * → Object trả về được lưu trong IoC Container.
 * → Bất kỳ class nào cần → Spring tự inject (Dependency Injection).
 *
 * ====================================================================
 * Khi nào dùng @Bean thay vì @Component?
 * ====================================================================
 * → @Component: dùng khi BẠN viết class đó (thêm annotation lên class).
 * → @Bean: dùng khi class đó từ THUE VIEN NGOÀI (bạn không sửa source code được).
 *    Ví dụ: RestTemplate là class của Spring → bạn không thể thêm @Component lên nó.
 *    → Phải dùng @Bean method để tạo instance và đăng ký với Spring.
 *
 * ====================================================================
 * Dependency Injection (DI) hoạt động thế nào?
 * ====================================================================
 * Ví dụ: AiServiceClient cần RestTemplate.
 *
 *   @Service
 *   public class AiServiceClient {
 *       private final RestTemplate restTemplate;  // Spring tự inject!
 *
 *       // Constructor injection (best practice)
 *       public AiServiceClient(RestTemplate restTemplate) {
 *           this.restTemplate = restTemplate;
 *       }
 *   }
 *
 * → Spring thấy AiServiceClient cần RestTemplate trong constructor.
 * → Spring tìm trong IoC Container → thấy RestTemplate bean (khai báo bên dưới).
 * → Spring tự truyền vào constructor → bạn KHÔNG cần "new RestTemplate()".
 * → Đây chính là "Inversion of Control" — Spring kiểm soát việc tạo object.
 */
@Configuration
public class AppConfig {

    /**
     * Tạo RestTemplate bean.
     *
     * RestTemplate dùng để gọi REST API bên ngoài (HTTP client).
     * Trong project này: Spring Boot gọi Python AI Service qua HTTP.
     *
     * Ví dụ sử dụng:
     *   restTemplate.postForObject("http://localhost:8000/api/match", request, MatchResponse.class);
     */
    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }
}
