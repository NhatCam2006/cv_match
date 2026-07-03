package com.cvmatch.exception;

import com.cvmatch.dto.response.ApiResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.HashMap;
import java.util.Map;

/**
 * Global Exception Handler — xử lý lỗi tập trung cho toàn bộ ứng dụng.
 *
 * ====================================================================
 * @ControllerAdvice là gì?
 * ====================================================================
 * → Cho phép khai báo các xử lý ngoại lệ chung trên tất cả các Controller.
 * → Thay vì đặt khối try-catch ở từng API method, mọi exception không được xử lý
 *   sẽ "trôi" lên đây để giải quyết.
 *
 * ====================================================================
 * @ExceptionHandler là gì?
 * ====================================================================
 * → Đánh dấu một method dùng để bắt một loại Exception cụ thể.
 * → Khi Exception đó xảy ra, Spring MVC sẽ tự động gọi method này để sinh ra response.
 *
 * ====================================================================
 * Thảo luận phỏng vấn:
 * ====================================================================
 * Q: Làm thế nào để validate dữ liệu đầu vào và xử lý lỗi Validation trong REST API?
 * A: 1. Sử dụng thư viện `spring-boot-starter-validation` và các annotation như @NotBlank, @Size... trong Request DTO.
 *    2. Thêm `@Valid` trước `@RequestBody` trong Controller.
 *    3. Nếu dữ liệu không hợp lệ, Spring throw `MethodArgumentNotValidException`.
 *    4. Viết handler trong `@ControllerAdvice` bắt exception này và trả về danh sách lỗi cụ thể dưới định dạng JSON.
 */
@ControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    /**
     * Bắt lỗi không tìm thấy tài nguyên (404).
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    @ResponseBody
    public ResponseEntity<ApiResponse<Void>> handleResourceNotFound(ResourceNotFoundException ex) {
        log.error("ResourceNotFoundException: {}", ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error(ex.getMessage()));
    }

    /**
     * Bắt lỗi upload file (400).
     */
    @ExceptionHandler(FileUploadException.class)
    @ResponseBody
    public ResponseEntity<ApiResponse<Void>> handleFileUploadException(FileUploadException ex) {
        log.error("FileUploadException: {}", ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(ex.getMessage()));
    }

    /**
     * Bắt lỗi không được phép (401).
     */
    @ExceptionHandler(UnauthorizedException.class)
    @ResponseBody
    public ResponseEntity<ApiResponse<Void>> handleUnauthorizedException(UnauthorizedException ex) {
        log.error("UnauthorizedException: {}", ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error(ex.getMessage()));
    }

    /**
     * Bắt lỗi Validation (Dữ liệu gửi lên không đúng định dạng yêu cầu).
     *
     * Ví dụ: Đăng ký thiếu email, password ngắn quá...
     * Trả về HTTP 400 và danh sách các trường bị lỗi.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseBody
    public ResponseEntity<ApiResponse<Map<String, String>>> handleValidationExceptions(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new HashMap<>();
        
        // Duyệt qua tất cả các lỗi trong binding result và đưa vào Map
        ex.getBindingResult().getAllErrors().forEach((error) -> {
            String fieldName = ((FieldError) error).getField();
            String errorMessage = error.getDefaultMessage();
            errors.put(fieldName, errorMessage);
        });
        
        log.error("Validation error: {}", errors);
        
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.success("Dữ liệu đầu vào không hợp lệ", errors));
    }

    /**
     * Bắt mọi lỗi runtime khác (Lỗi hệ thống không lường trước - 500).
     */
    @ExceptionHandler(Exception.class)
    @ResponseBody
    public ResponseEntity<ApiResponse<Void>> handleGlobalException(Exception ex) {
        log.error("Hệ thống xảy ra lỗi không lường trước: ", ex);
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Đã xảy ra lỗi hệ thống. Vui lòng thử lại sau. Chi tiết: " + ex.getMessage()));
    }
}
