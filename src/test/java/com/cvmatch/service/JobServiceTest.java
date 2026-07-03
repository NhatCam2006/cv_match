package com.cvmatch.service;

import com.cvmatch.dto.request.JobCreateRequest;
import com.cvmatch.dto.request.JobUpdateRequest;
import com.cvmatch.dto.response.JobResponse;
import com.cvmatch.entity.Job;
import com.cvmatch.entity.User;
import com.cvmatch.enums.JobStatus;
import com.cvmatch.enums.Role;
import com.cvmatch.repository.JobRepository;
import com.cvmatch.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit Test cho JobService sử dụng JUnit 5 + Mockito.
 *
 * ====================================================================
 * @ExtendWith(MockitoExtension.class) là gì?
 * ====================================================================
 * → Kích hoạt Mockito extension cho JUnit 5.
 * → Tự động khởi tạo các trường có đánh dấu @Mock và @InjectMocks.
 * → Giúp bạn mock dependencies thay vì kết nối thật vào Database.
 *
 * ====================================================================
 * @Mock vs @InjectMocks
 * ====================================================================
 * → @Mock: Tạo ra một phiên bản "giả lập" (mock object) của dependency.
 *    Ví dụ: Mockito tạo ra JobRepository giả lập.
 *    Bạn có thể điều khiển hành vi của nó bằng: `when(mock.method()).thenReturn(value)`
 *
 * → @InjectMocks: Tạo ra một instance thực sự của class cần test (JobService)
 *    và tự động "bơm" (inject) các mock object ở trên vào qua constructor.
 *
 * ====================================================================
 * Quy trình viết Test Case (AAA Pattern):
 * ====================================================================
 * 1. Arrange: Chuẩn bị dữ liệu mẫu và thiết lập hành vi giả lập (mock behaviour).
 * 2. Act: Thực thi method cần test.
 * 3. Assert: Kiểm tra kết quả trả về có khớp kỳ vọng không.
 */
@ExtendWith(MockitoExtension.class)
public class JobServiceTest {

    @Mock
    private JobRepository jobRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private JobService jobService;

    private User adminUser;
    private Job sampleJob;

    /**
     * Chạy trước MỖI test case để chuẩn bị dữ liệu sạch.
     */
    @BeforeEach
    void setUp() {
        adminUser = User.builder()
                .id(1L)
                .email("admin@cvmatch.com")
                .password("encoded_pass")
                .fullName("System Admin")
                .role(Role.ADMIN)
                .build();

        sampleJob = Job.builder()
                .id(100L)
                .title("Java Spring Boot Developer")
                .description("Yêu cầu phát triển REST API...")
                .requirements("Có 1-2 năm kinh nghiệm Java...")
                .status(JobStatus.ACTIVE)
                .createdBy(adminUser)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("Tìm Job theo ID thành công khi ID tồn tại")
    void getJobById_Success() {
        // Arrange (Thiết lập giả lập)
        when(jobRepository.findById(100L)).thenReturn(Optional.of(sampleJob));

        // Act (Thực hiện hành động test)
        JobResponse response = jobService.getJobById(100L);

        // Assert (Kiểm chứng kết quả)
        assertNotNull(response);
        assertEquals(100L, response.getId());
        assertEquals("Java Spring Boot Developer", response.getTitle());
        assertEquals("ACTIVE", response.getStatus());
        
        // Xác nhận Repository.findById được gọi đúng 1 lần với tham số 100L
        verify(jobRepository, times(1)).findById(100L);
    }

    @Test
    @DisplayName("Tìm Job theo ID thất bại, ném Exception khi ID không tồn tại")
    void getJobById_NotFound_ThrowsException() {
        // Arrange
        when(jobRepository.findById(999L)).thenReturn(Optional.empty());

        // Act & Assert
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {
            jobService.getJobById(999L);
        });

        assertTrue(exception.getMessage().contains("Không tìm thấy job với ID: 999"));
        verify(jobRepository, times(1)).findById(999L);
    }

    @Test
    @DisplayName("Tạo Job mới thành công cho Admin")
    void createJob_Success() {
        // Arrange
        JobCreateRequest request = new JobCreateRequest();
        request.setTitle("Java Spring Boot Developer");
        request.setDescription("Yêu cầu phát triển REST API...");
        request.setRequirements("Có 1-2 năm kinh nghiệm Java...");

        when(userRepository.findByEmail("admin@cvmatch.com")).thenReturn(Optional.of(adminUser));
        when(jobRepository.save(any(Job.class))).thenReturn(sampleJob);

        // Act
        JobResponse response = jobService.createJob(request, "admin@cvmatch.com");

        // Assert
        assertNotNull(response);
        assertEquals(100L, response.getId());
        assertEquals("Java Spring Boot Developer", response.getTitle());
        
        verify(userRepository, times(1)).findByEmail("admin@cvmatch.com");
        verify(jobRepository, times(1)).save(any(Job.class));
    }
}
