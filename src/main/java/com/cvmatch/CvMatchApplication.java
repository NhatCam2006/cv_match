package com.cvmatch;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Điểm khởi đầu (entry point) của ứng dụng CV Match.
 *
 * ====================================================================
 * @SpringBootApplication là annotation "3-trong-1", bao gồm:
 * ====================================================================
 *
 * 1. @Configuration
 *    → Đánh dấu class này là nguồn cấu hình.
 *    → Có thể khai báo @Bean method bên trong.
 *
 * 2. @EnableAutoConfiguration
 *    → Spring Boot tự động cấu hình dựa trên dependencies trong pom.xml.
 *    → Ví dụ: có spring-boot-starter-web → tự cấu hình Tomcat + MVC.
 *    → Có spring-boot-starter-data-jpa → tự cấu hình DataSource + Hibernate.
 *
 * 3. @ComponentScan
 *    → Tự động scan tất cả class trong package "com.cvmatch" và sub-packages.
 *    → Tìm các class có annotation @Component, @Service, @Repository, @Controller
 *      và đưa chúng vào IoC Container (tạo bean).
 *
 * ====================================================================
 * SpringApplication.run() làm gì?
 * ====================================================================
 * 1. Tạo IoC Container (ApplicationContext)
 * 2. Scan và đăng ký tất cả beans
 * 3. Khởi động embedded Tomcat server
 * 4. Ứng dụng sẵn sàng nhận request tại http://localhost:8080
 */
@SpringBootApplication
public class CvMatchApplication {

    public static void main(String[] args) {
        SpringApplication.run(CvMatchApplication.class, args);
    }
}
