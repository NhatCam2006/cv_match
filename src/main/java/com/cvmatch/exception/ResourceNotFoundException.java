package com.cvmatch.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Exception dùng khi không tìm thấy tài nguyên trong Database (ví dụ: Job, User, CvFile).
 *
 * ====================================================================
 * @ResponseStatus là gì?
 * ====================================================================
 * → Định nghĩa HTTP Status code sẽ trả về khi Exception này bị throw.
 * → Ở đây là HttpStatus.NOT_FOUND (HTTP 404).
 * → Nếu không có GlobalExceptionHandler bắt exception này, Spring Boot tự động
 *   trả về status 404 cho client.
 *
 * Nhưng trong project này, chúng ta dùng GlobalExceptionHandler để format lại response
 * cho đẹp mắt và chuẩn chỉnh, nên status sẽ được set trong Handler.
 */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class ResourceNotFoundException extends RuntimeException {
    
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
