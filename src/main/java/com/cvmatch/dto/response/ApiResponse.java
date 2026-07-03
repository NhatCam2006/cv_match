package com.cvmatch.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * =====================================================
 * API RESPONSE - Wrapper chuẩn cho mọi API response
 * =====================================================
 *
 * 【TẠI SAO CẦN RESPONSE WRAPPER?】
 * Thay vì mỗi API trả kiểu khác nhau:
 *   GET /jobs      → List<Job>
 *   POST /login    → AuthResponse
 *   DELETE /job/1  → String "Deleted"
 *
 * Ta bọc tất cả trong ApiResponse thống nhất:
 *   {
 *     "success": true,
 *     "message": "Thành công",
 *     "data": { ... }   ← dữ liệu thực tế nằm ở đây
 *   }
 *
 * Lợi ích:
 * 1. Client luôn biết cấu trúc response → parse dễ dàng
 * 2. Có trường "success" để check nhanh thành công/thất bại
 * 3. Có trường "message" để hiển thị thông báo cho user
 * 4. Có trường "data" chứa dữ liệu (có thể null nếu lỗi)
 *
 * 【JAVA GENERICS - <T>】
 * <T> là Generic Type Parameter = kiểu dữ liệu linh hoạt.
 *
 * ApiResponse<AuthResponse> → data có kiểu AuthResponse
 * ApiResponse<List<JobResponse>> → data có kiểu List<JobResponse>
 * ApiResponse<Void> → không có data (chỉ có message)
 *
 * Tại sao dùng Generics?
 * → Type-safe: Compiler kiểm tra kiểu tại compile-time
 * → Không cần ép kiểu (casting) khi lấy data ra
 *
 * 【@JsonInclude(JsonInclude.Include.NON_NULL)】
 * Jackson annotation: khi serialize thành JSON, BỎ QUA field có giá trị null.
 * Ví dụ: nếu data = null → JSON sẽ KHÔNG có trường "data"
 * → Response gọn hơn, client không nhận field thừa.
 *
 * 【CÂU HỎI PHỎNG VẤN】
 * Q: Generics bị type erasure là gì?
 * A: Tại runtime, Java xóa thông tin generic → ApiResponse<String> và
 *    ApiResponse<Integer> đều thành ApiResponse. Type chỉ tồn tại ở compile-time.
 *    → Không thể dùng instanceof để check generic type tại runtime.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {

    /**
     * true = thành công, false = thất bại.
     * Client check field này trước tiên để xử lý logic.
     */
    private boolean success;

    /**
     * Thông báo mô tả kết quả.
     * Thành công: "Đăng nhập thành công", "Tạo job thành công"
     * Thất bại: "Email đã tồn tại", "Không tìm thấy job"
     */
    private String message;

    /**
     * Dữ liệu trả về (generic type T).
     * Có thể là bất kỳ kiểu nào: AuthResponse, List<JobResponse>, null...
     */
    private T data;

    // =========================================================
    // STATIC FACTORY METHODS
    // =========================================================

    /**
     * 【STATIC FACTORY METHOD PATTERN】
     * Thay vì dùng constructor:
     *   new ApiResponse<>(true, "OK", data)  → khó đọc, không rõ ý nghĩa
     *
     * Dùng static method:
     *   ApiResponse.success(data)  → rõ ràng, dễ đọc
     *
     * Đây là pattern được Joshua Bloch (tác giả Effective Java) khuyến nghị:
     * "Consider static factory methods instead of constructors" (Item 1)
     *
     * Lợi ích:
     * 1. Tên method mô tả mục đích: success(), error()
     * 2. Có thể return subclass hoặc cached instance
     * 3. Giảm verbose code khi tạo object
     */

    /**
     * Tạo response thành công với data.
     * Ví dụ: ApiResponse.success(authResponse)
     * → { "success": true, "message": "Thành công", "data": {...} }
     */
    public static <T> ApiResponse<T> success(T data) {
        return ApiResponse.<T>builder()
                .success(true)
                .message("Thành công")
                .data(data)
                .build();
    }

    /**
     * Tạo response thành công với message tùy chỉnh và data.
     * Ví dụ: ApiResponse.success("Đăng nhập thành công", authResponse)
     */
    public static <T> ApiResponse<T> success(String message, T data) {
        return ApiResponse.<T>builder()
                .success(true)
                .message(message)
                .data(data)
                .build();
    }

    /**
     * Tạo response lỗi chỉ với message (không có data).
     * Ví dụ: ApiResponse.error("Email đã tồn tại")
     * → { "success": false, "message": "Email đã tồn tại" }
     *
     * Lưu ý: return type là ApiResponse<T> với T không xác định
     * → Client có thể gán vào bất kỳ ApiResponse<Xxx> nào.
     */
    public static <T> ApiResponse<T> error(String message) {
        return ApiResponse.<T>builder()
                .success(false)
                .message(message)
                .build();
    }
}
