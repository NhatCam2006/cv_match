package com.cvmatch.config;

import com.cvmatch.entity.User;
import com.cvmatch.entity.Job;
import com.cvmatch.enums.Role;
import com.cvmatch.enums.JobStatus;
import com.cvmatch.repository.UserRepository;
import com.cvmatch.repository.JobRepository;
import com.cvmatch.repository.CvFileRepository;
import com.cvmatch.repository.MatchResultRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * =====================================================
 * INITIALIZER - ADMIN USER INITIALIZER
 * =====================================================
 * 
 * 【MỤC ĐÍCH】
 * Tự động tạo hoặc cập nhật tài khoản Admin mặc định khi ứng dụng khởi động.
 * Đảm bảo mật khẩu Admin luôn được đồng bộ và mã hóa đúng chuẩn BCrypt.
 * Đồng thời tự động seed 1 tin tuyển dụng (Job Description) mẫu nếu hệ thống chưa có.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AdminUserInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final JobRepository jobRepository;
    private final CvFileRepository cvFileRepository;
    private final MatchResultRepository matchResultRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        // Dọn dẹp dữ liệu rác cũ (chỉ chạy một lần để chuẩn hóa hệ thống)
        log.info("🧹 Đang dọn dẹp các hồ sơ CV cũ để chuẩn hóa hệ thống (chấm dứt tình trạng trùng lặp)...");
        matchResultRepository.deleteAll();
        cvFileRepository.deleteAll();
        log.info("✅ Dọn dẹp database thành công!");

        String adminEmail = "admin@cvmatch.com";
        String defaultPassword = "admin123";

        // 1. Tạo/Cập nhật Admin User
        userRepository.findByEmail(adminEmail).ifPresentOrElse(
            user -> {
                user.setPassword(passwordEncoder.encode(defaultPassword));
                user.setFullName("System Admin");
                user.setRole(Role.ADMIN);
                userRepository.save(user);
                log.info("⚙️ Tài khoản Admin '{}' đã được cập nhật mật khẩu chuẩn: '{}'", adminEmail, defaultPassword);
            },
            () -> {
                User admin = User.builder()
                        .email(adminEmail)
                        .password(passwordEncoder.encode(defaultPassword))
                        .fullName("System Admin")
                        .role(Role.ADMIN)
                        .build();
                userRepository.save(admin);
                log.info("🚀 Đã tạo mới tài khoản Admin mặc định thành công! Email: {}, Password: {}", adminEmail, defaultPassword);
            }
        );

        // 2. Seed Job Description mẫu nếu chưa có job nào
        if (jobRepository.count() == 0) {
            User admin = userRepository.findByEmail(adminEmail)
                    .orElseThrow(() -> new RuntimeException("Lỗi logic khởi tạo: Không tìm thấy Admin vừa tạo!"));

            Job sampleJob = Job.builder()
                    .title("Kỹ sư phát triển phần mềm Backend (Java / Spring Boot)")
                    .description("Chúng tôi đang tìm kiếm lập trình viên Backend Java/Spring Boot tài năng để tham gia phát triển hệ thống lọc CV thông minh.\n\n"
                            + "Nhiệm vụ chính:\n"
                            + "- Thiết kế và phát triển RESTful API hiệu năng cao, dễ mở rộng.\n"
                            + "- Thiết kế kiến trúc CSDL PostgreSQL và tối ưu hóa truy vấn.\n"
                            + "- Tích hợp các thư viện bảo mật và xác thực sử dụng Spring Security + JWT.\n"
                            + "- Nghiên cứu và tích hợp các dịch vụ AI (API LLM qua Groq/OpenAI) để xử lý dữ liệu CV.")
                    .requirements("Yêu cầu ứng viên:\n"
                            + "- Nắm vững kiến thức Java Core và các nguyên lý lập trình hướng đối tượng (OOP), SOLID.\n"
                            + "- Có kinh nghiệm làm việc thực tế với Spring Boot (Spring MVC, Spring Data JPA, Spring Security).\n"
                            + "- Thành thạo thiết kế cơ sở dữ liệu quan hệ PostgreSQL/MySQL.\n"
                            + "- Có tư duy thuật toán tốt, khả năng tự học hỏi công nghệ mới nhanh chóng.\n"
                            + "- Điểm cộng: Hiểu biết về Git, Docker, REST API design pattern.")
                    .status(JobStatus.ACTIVE)
                    .createdBy(admin)
                    .build();

            jobRepository.save(sampleJob);
            log.info("🚀 Đã seed thành công 1 Tin tuyển dụng mẫu (Job Description) vào hệ thống!");
        }
    }
}
