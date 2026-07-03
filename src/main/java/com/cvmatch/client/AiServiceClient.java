package com.cvmatch.client;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;

/**
 * Client gọi AI Service (Python FastAPI) để so khớp CV với Job.
 *
 * ====================================================================
 * Tại sao tách thành class riêng (Client class)?
 * ====================================================================
 * → Single Responsibility Principle: mỗi class chỉ làm 1 việc.
 * → AiServiceClient chỉ lo việc GIAO TIẾP với AI service.
 * → MatchService lo logic nghiệp vụ (khi nào gọi, xử lý kết quả).
 *
 * Trong kiến trúc microservice:
 *   Spring Boot App ──HTTP──→ Python AI Service
 *       (client)                  (server)
 *
 * → AiServiceClient = "cầu nối" giữa 2 service.
 * → Dùng RestTemplate để gọi HTTP.
 *
 * ====================================================================
 * RestTemplate là gì?
 * ====================================================================
 * → HTTP client của Spring — dùng để gọi REST API bên ngoài.
 * → Hỗ trợ: GET, POST, PUT, DELETE, PATCH...
 * → Tự serialize/deserialize JSON ↔ Java object (dùng Jackson).
 *
 * Method quan trọng:
 *   getForObject(url, ResponseType.class)     → GET request
 *   postForObject(url, request, Response.class) → POST request
 *   exchange(url, method, entity, Response.class) → flexible, hỗ trợ headers
 *
 * Lưu ý: RestTemplate đang bị deprecate dần!
 * → Spring khuyến khích dùng WebClient (reactive, non-blocking) thay thế.
 * → Nhưng RestTemplate vẫn phổ biến trong project đang chạy.
 * → Với project học tập, RestTemplate đủ dùng và dễ hiểu hơn.
 *
 * Câu hỏi phỏng vấn:
 * Q: RestTemplate khác WebClient như thế nào?
 * A: RestTemplate: synchronous (blocking) — thread chờ response.
 *    WebClient: asynchronous (non-blocking) — thread không chờ, dùng reactive.
 *    Trong project lớn, WebClient tốt hơn vì không block thread → scalable hơn.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class AiServiceClient {

    /**
     * RestTemplate bean — đã khai báo trong AppConfig.java.
     * Spring tự inject qua constructor (vì @RequiredArgsConstructor + final).
     */
    private final RestTemplate restTemplate;

    /**
     * URL của AI Service — đọc từ application.yml.
     *
     * application.yml:
     *   ai-service:
     *     url: http://localhost:8000
     *
     * Lưu ý: dùng dấu gạch ngang "ai-service" trong YAML,
     * nhưng @Value vẫn đọc được (Spring relaxed binding).
     */
    @Value("${ai-service.url}")
    private String aiServiceUrl;

    // ====================================================================
    // INNER STATIC CLASSES — DTO cho request/response với AI Service
    // ====================================================================

    /**
     * Request gửi đến AI Service.
     *
     * ====================================================================
     * Tại sao dùng Inner Static Class?
     * ====================================================================
     * → Các DTO này CHỈ dùng bên trong AiServiceClient → không cần tạo file riêng.
     * → static class: không gắn với instance của outer class → hiệu quả hơn.
     * → Nếu class khác cần dùng → truy cập: AiServiceClient.AiMatchRequest
     *
     * Lombok annotations:
     * → @Data: getter, setter, toString, equals, hashCode
     * → @Builder: Builder pattern (tạo object dễ đọc)
     * → @NoArgsConstructor: constructor không tham số (Jackson cần để deserialize)
     * → @AllArgsConstructor: constructor tất cả tham số (Builder cần)
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AiMatchRequest {
        /** Nội dung CV (text hoặc file path — AI service sẽ parse) */
        private String cvText;

        /** Mô tả công việc */
        private String jobDescription;

        /** Yêu cầu công việc */
        private String jobRequirements;
    }

    /**
     * Response nhận từ AI Service.
     *
     * AI Service trả về JSON:
     * {
     *   "score": 85.5,
     *   "analysis": "CV phù hợp với vị trí...",
     *   "strengths": "Kinh nghiệm Java 5 năm...",
     *   "weaknesses": "Thiếu kinh nghiệm Cloud..."
     * }
     *
     * → Jackson (thư viện JSON của Spring) tự convert JSON → AiMatchResponse.
     * → Tên field trong Java phải KHỚP với key trong JSON.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AiMatchResponse {
        /** Điểm match (0-100) — BigDecimal cho chính xác */
        private BigDecimal score;

        /** Phân tích tổng quan */
        private String analysis;

        /** Điểm mạnh của ứng viên */
        private String strengths;

        /** Điểm yếu / cần cải thiện */
        private String weaknesses;
    }

    /**
     * Gọi AI Service để so khớp CV với Job.
     *
     * ====================================================================
     * RestTemplate.postForObject() — Gửi POST request
     * ====================================================================
     * Cú pháp: postForObject(url, requestBody, responseType)
     *   - url: URL đích (http://localhost:8000/api/match)
     *   - requestBody: object Java → Spring tự convert thành JSON
     *   - responseType: class của response → Spring tự convert JSON thành object Java
     *
     * Luồng xử lý:
     *   1. AiMatchRequest object
     *   2. → Jackson serialize thành JSON string
     *   3. → HTTP POST đến AI Service
     *   4. ← AI Service trả JSON response
     *   5. → Jackson deserialize thành AiMatchResponse object
     *
     * ====================================================================
     * HttpEntity — Đóng gói request body + headers
     * ====================================================================
     * → HttpEntity<T> chứa: body (data) + headers (metadata).
     * → Headers quan trọng: Content-Type, Authorization, Accept.
     * → Ở đây set Content-Type: application/json để AI Service biết data format.
     *
     * ====================================================================
     * Error Handling cho External Service
     * ====================================================================
     * → External service có thể: không chạy, chậm, trả lỗi, timeout...
     * → LUÔN phải try-catch khi gọi external service!
     * → RestClientException: base exception cho mọi lỗi RestTemplate.
     *   - HttpClientErrorException: HTTP 4xx (client error)
     *   - HttpServerErrorException: HTTP 5xx (server error)
     *   - ResourceAccessException: không kết nối được (service down)
     *
     * @param cvText Nội dung CV (text hoặc file path)
     * @param jobDescription Mô tả công việc
     * @param jobRequirements Yêu cầu công việc
     * @return AiMatchResponse hoặc null nếu lỗi
     */
    public AiMatchResponse matchCvWithJob(String cvText, String jobDescription, String jobRequirements) {
        String matchUrl = aiServiceUrl + "/api/match";
        log.info("Gọi AI Service: POST {}", matchUrl);

        try {
            // Bước 1: Tạo request body
            AiMatchRequest request = AiMatchRequest.builder()
                    .cvText(cvText)
                    .jobDescription(jobDescription)
                    .jobRequirements(jobRequirements)
                    .build();

            // Bước 2: Tạo headers (Content-Type: application/json)
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            /*
             * Bước 3: Đóng gói body + headers thành HttpEntity.
             *
             * HttpEntity<AiMatchRequest>:
             * → Generic type <AiMatchRequest> cho biết body có kiểu AiMatchRequest.
             * → Spring tự serialize body thành JSON (nhờ Jackson).
             */
            HttpEntity<AiMatchRequest> entity = new HttpEntity<>(request, headers);

            /*
             * Bước 4: Gửi POST request và nhận response.
             *
             * postForObject():
             * → Tham số 1: URL đích
             * → Tham số 2: HttpEntity (body + headers)
             * → Tham số 3: Class của response (Spring tự deserialize JSON → object)
             *
             * Nếu muốn truy cập HTTP status code + headers của response:
             * → Dùng exchange() thay vì postForObject():
             *   ResponseEntity<AiMatchResponse> response =
             *       restTemplate.exchange(url, HttpMethod.POST, entity, AiMatchResponse.class);
             *   response.getStatusCode();  // HTTP status
             *   response.getHeaders();     // Response headers
             *   response.getBody();        // Response body
             */
            AiMatchResponse response = restTemplate.postForObject(matchUrl, entity, AiMatchResponse.class);

            if (response != null) {
                log.info("AI Service trả về score: {}", response.getScore());
            } else {
                log.warn("AI Service trả về null response");
            }

            return response;

        } catch (RestClientException e) {
            /*
             * ====================================================================
             * Xử lý lỗi khi gọi External Service
             * ====================================================================
             * Các lỗi có thể xảy ra:
             * 1. Service chưa chạy → ResourceAccessException: Connection refused
             * 2. Service bị chậm → ResourceAccessException: Read timed out
             * 3. Service trả HTTP 4xx → HttpClientErrorException
             * 4. Service trả HTTP 5xx → HttpServerErrorException
             *
             * Trong production nên:
             * → Retry (thử lại 2-3 lần) — dùng Spring Retry hoặc Resilience4j
             * → Circuit Breaker (ngắt mạch nếu service liên tục lỗi)
             * → Fallback (trả giá trị mặc định nếu service không khả dụng)
             */
            log.error("Lỗi khi gọi AI Service: {}", e.getMessage(), e);
            return null;
        }
    }
}
