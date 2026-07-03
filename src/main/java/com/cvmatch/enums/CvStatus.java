package com.cvmatch.enums;

/**
 * =====================================================
 * ENUM CV STATUS - Trạng thái xử lý file CV
 * =====================================================
 *
 * 【MỤC ĐÍCH】
 * Theo dõi trạng thái xử lý của file CV sau khi upload.
 * Quy trình: Upload → PENDING → (AI xử lý) → PROCESSED hoặc FAILED.
 *
 * 【FLOW XỬ LÝ CV】
 *
 *   ┌──────────┐     ┌───────────┐     ┌────────────┐
 *   │  PENDING  │────→│ AI Phân   │────→│ PROCESSED  │
 *   │ (Chờ xử  │     │ tích CV   │     │ (Thành     │
 *   │  lý)     │     │           │     │  công)     │
 *   └──────────┘     └─────┬─────┘     └────────────┘
 *                          │
 *                          │ (Lỗi)
 *                          ▼
 *                    ┌────────────┐
 *                    │   FAILED   │
 *                    │ (Thất bại) │
 *                    └────────────┘
 *
 * 【TẠI SAO CẦN TRẠNG THÁI?】
 * 1. Xử lý bất đồng bộ (async): Upload CV xong → trả về ngay cho user,
 *    AI xử lý ở background → cập nhật trạng thái sau.
 * 2. Theo dõi: Biết được bao nhiêu CV chưa xử lý, bao nhiêu bị lỗi.
 * 3. Retry: CV bị FAILED có thể thử xử lý lại.
 *
 * 【SỬ DỤNG TRONG CODE】
 * - CvFileRepository: countByStatus(CvStatus.PENDING) → đếm CV chưa xử lý
 * - Dashboard: hiển thị thống kê trạng thái CV
 * - Worker/Scheduler: lấy CV PENDING để xử lý
 */
public enum CvStatus {

    /**
     * PENDING: CV đã upload nhưng chưa được AI phân tích.
     * Đây là trạng thái mặc định khi user upload CV lên hệ thống.
     */
    PENDING,

    /**
     * PROCESSED: CV đã được AI phân tích thành công.
     * Nội dung CV đã được trích xuất và sẵn sàng để match với Job.
     */
    PROCESSED,

    /**
     * FAILED: Quá trình phân tích CV bị lỗi.
     * Nguyên nhân có thể: file bị hỏng, format không hỗ trợ,
     * API AI bị timeout, v.v.
     * CV ở trạng thái này có thể được retry (thử lại).
     */
    FAILED
}
