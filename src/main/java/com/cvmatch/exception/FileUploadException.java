package com.cvmatch.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Exception dùng khi có lỗi xảy ra trong quá trình upload file (định dạng sai, dung lượng quá lớn, lỗi ghi disk).
 *
 * Trả về HTTP 400 Bad Request.
 */
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class FileUploadException extends RuntimeException {
    
    public FileUploadException(String message) {
        super(message);
    }
}
