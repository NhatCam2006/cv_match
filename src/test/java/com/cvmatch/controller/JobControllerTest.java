package com.cvmatch.controller;

import com.cvmatch.dto.response.JobResponse;
import com.cvmatch.service.JobService;
import com.cvmatch.util.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Controller Test cho JobController sử dụng @WebMvcTest và MockMvc.
 *
 * ====================================================================
 * @WebMvcTest là gì?
 * ====================================================================
 * → Chỉ load tầng Web (Controller, Filter, Security Config).
 * → KHÔNG load Service, Repository, Database.
 * → Giúp test các API Endpoints độc lập với tốc độ rất nhanh.
 *
 * ====================================================================
 * @MockBean là gì?
 * ====================================================================
 * → Đăng ký một Mock Object vào Spring Application Context.
 * → Khi Controller gọi service bean → Spring tự đưa mock bean này vào.
 *
 * ====================================================================
 * @WithMockUser là gì?
 * ====================================================================
 * → Giả lập một người dùng đã đăng nhập (authenticated user) với các quyền cụ thể.
 * → Rất cần thiết vì JobController được bảo vệ bởi Spring Security.
 */
@WebMvcTest(JobController.class)
public class JobControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private JobService jobService;

    // Phải mock JwtUtil vì JwtAuthenticationFilter cần nó để khởi động Security Filter Chain
    @MockBean
    private JwtUtil jwtUtil;

    private JobResponse sampleJobResponse;

    @BeforeEach
    void setUp() {
        sampleJobResponse = JobResponse.builder()
                .id(100L)
                .title("Java Spring Boot Developer")
                .description("Yêu cầu phát triển REST API...")
                .requirements("Có 1-2 năm kinh nghiệm Java...")
                .status("ACTIVE")
                .createdByName("System Admin")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("Lấy chi tiết Job thành công khi đã xác thực người dùng")
    @WithMockUser(username = "test@cvmatch.com", roles = {"USER"})
    void getJobById_Success() throws Exception {
        // Arrange
        when(jobService.getJobById(100L)).thenReturn(sampleJobResponse);

        // Act & Assert (Gửi request và kiểm tra kết quả)
        mockMvc.perform(get("/api/jobs/100")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk()) // HTTP 200 OK
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Lấy chi tiết job thành công"))
                .andExpect(jsonPath("$.data.id").value(100))
                .andExpect(jsonPath("$.data.title").value("Java Spring Boot Developer"));
    }

    @Test
    @DisplayName("Không được phép lấy chi tiết Job khi chưa đăng nhập (401)")
    void getJobById_Unauthorized() throws Exception {
        // Gửi request không có mock user
        mockMvc.perform(get("/api/jobs/100")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized()); // HTTP 401 Unauthorized
    }
}
