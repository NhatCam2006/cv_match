package com.cvmatch.service;

import com.cvmatch.client.AiServiceClient;
import com.cvmatch.client.AiServiceClient.AiMatchResponse;
import com.cvmatch.dto.response.MatchResultResponse;
import com.cvmatch.entity.CvFile;
import com.cvmatch.entity.Job;
import com.cvmatch.entity.MatchResult;
import com.cvmatch.enums.CvStatus;
import com.cvmatch.repository.CvFileRepository;
import com.cvmatch.repository.JobRepository;
import com.cvmatch.repository.MatchResultRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Service quản lý nghiệp vụ matching CV với Job (qua AI Service).
 *
 * ====================================================================
 * Luồng Matching (AI-powered CV Screening)
 * ====================================================================
 *
 *   CvService.uploadCv()
 *       ↓ gọi
 *   MatchService.matchCvWithJob(cvFileId, jobId)   ← class này
 *       ↓
 *   1. Lấy CvFile + Job từ database
 *       ↓
 *   2. Đọc nội dung CV (file path — AI service sẽ parse PDF)
 *       ↓
 *   3. Gọi AiServiceClient.matchCvWithJob()
 *       ↓ HTTP POST
 *   4. Python AI Service phân tích CV vs Job
 *       ↓ trả kết quả
 *   5. Nhận AiMatchResponse (score, analysis, strengths, weaknesses)
 *       ↓
 *   6. Tạo MatchResult entity → lưu vào database
 *       ↓
 *   7. Cập nhật CvFile.status = PROCESSED (hoặc FAILED)
 *       ↓
 *   8. Trả về MatchResultResponse
 *
 * ====================================================================
 * Status Management Pattern
 * ====================================================================
 * CvFile có 3 trạng thái (CvStatus enum):
 *   PENDING   → vừa upload, chưa xử lý
 *   PROCESSED → AI đã phân tích xong, có kết quả
 *   FAILED    → AI phân tích thất bại
 *
 * Luồng trạng thái:
 *   PENDING → PROCESSED (thành công)
 *   PENDING → FAILED (thất bại)
 *   FAILED  → PROCESSED (retry thành công)
 *
 * Đây là State Pattern — quản lý trạng thái entity qua vòng đời.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class MatchService {

    private final MatchResultRepository matchResultRepository;
    private final CvFileRepository cvFileRepository;
    private final JobRepository jobRepository;
    private final AiServiceClient aiServiceClient;

    /**
     * So khớp CV với Job qua AI Service.
     *
     * ====================================================================
     * @Transactional — Đảm bảo tính nhất quán dữ liệu
     * ====================================================================
     * → Method này thực hiện NHIỀU thao tác DB:
     *   1. Đọc CvFile
     *   2. Đọc Job
     *   3. Tạo MatchResult
     *   4. Cập nhật CvFile.status
     *
     * → Nếu bước 4 thất bại → rollback bước 3 (MatchResult không được lưu).
     * → Tất cả thành công HOẶC tất cả thất bại → ACID principle.
     *
     * ACID là gì? (câu hỏi phỏng vấn phổ biến)
     *   A - Atomicity: tất cả hoặc không gì cả
     *   C - Consistency: dữ liệu luôn hợp lệ
     *   I - Isolation: transaction không ảnh hưởng lẫn nhau
     *   D - Durability: dữ liệu đã commit không bị mất
     *
     * @param cvFileId ID của CvFile đã upload
     * @param jobId ID của Job cần so khớp
     * @return MatchResultResponse — kết quả matching
     */
    @Transactional
    public MatchResultResponse matchCvWithJob(Long cvFileId, Long jobId) {
        log.info("Bắt đầu matching CV ID: {} với Job ID: {}", cvFileId, jobId);

        // Bước 1: Lấy CvFile và Job từ database
        CvFile cvFile = cvFileRepository.findById(cvFileId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy CV với ID: " + cvFileId));

        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy Job với ID: " + jobId));

        /*
         * Bước 2: Chuẩn bị nội dung CV để gửi cho AI Service.
         *
         * Hiện tại: gửi file path → AI service tự đọc và parse PDF.
         * Trong production nâng cao hơn:
         * → Có thể dùng Apache PDFBox hoặc Apache Tika để extract text từ PDF.
         * → Rồi gửi text thuần cho AI service.
         *
         * Ví dụ với PDFBox:
         *   PDDocument doc = PDDocument.load(new File(cvFile.getFilePath()));
         *   PDFTextStripper stripper = new PDFTextStripper();
         *   String text = stripper.getText(doc);
         */
        String cvText = cvFile.getFilePath();   // Gửi file path — AI service sẽ parse

        // Bước 3: Gọi AI Service qua AiServiceClient
        AiMatchResponse aiResponse = aiServiceClient.matchCvWithJob(
                cvText,
                job.getDescription(),
                job.getRequirements()
        );

        // Bước 4: Xử lý kết quả
        if (aiResponse != null && aiResponse.getScore() != null) {
            // ========== THÀNH CÔNG ==========
            log.info("Matching thành công: CV ID: {}, Score: {}", cvFileId, aiResponse.getScore());

            // Tìm MatchResult cũ hoặc khởi tạo mới (tránh trùng khóa unique)
            MatchResult matchResult = matchResultRepository.findByCvFileIdAndJobId(cvFile.getId(), job.getId())
                    .orElse(new MatchResult());

            matchResult.setCvFile(cvFile);
            matchResult.setJob(job);
            matchResult.setScore(aiResponse.getScore());
            matchResult.setAnalysis(aiResponse.getAnalysis());
            matchResult.setStrengths(aiResponse.getStrengths());
            matchResult.setWeaknesses(aiResponse.getWeaknesses());
            matchResult.setCreatedAt(java.time.LocalDateTime.now());

            // Lưu MatchResult vào database
            MatchResult savedResult = matchResultRepository.save(matchResult);

            // Cập nhật trạng thái CvFile → PROCESSED
            cvFile.setStatus(CvStatus.PROCESSED);
            cvFileRepository.save(cvFile);

            log.info("Đã lưu MatchResult ID: {}, score: {}", savedResult.getId(), savedResult.getScore());
            return mapToResponse(savedResult);

        } else {
            // ========== THẤT BẠI ==========
            log.error("AI Service trả về null/empty cho CV ID: {}", cvFileId);

            // Cập nhật trạng thái CvFile → FAILED
            cvFile.setStatus(CvStatus.FAILED);
            cvFileRepository.save(cvFile);

            // Tạo/Cập nhật MatchResult thất bại với score = 0
            MatchResult failedResult = matchResultRepository.findByCvFileIdAndJobId(cvFile.getId(), job.getId())
                    .orElse(new MatchResult());
            
            failedResult.setCvFile(cvFile);
            failedResult.setJob(job);
            failedResult.setScore(BigDecimal.ZERO);
            failedResult.setAnalysis("AI Service không phản hồi hoặc trả lỗi. Vui lòng thử lại sau.");
            failedResult.setStrengths("");
            failedResult.setWeaknesses("");
            failedResult.setCreatedAt(java.time.LocalDateTime.now());

            MatchResult savedResult = matchResultRepository.save(failedResult);
            return mapToResponse(savedResult);
        }
    }

    /**
     * Lấy kết quả matching theo Job — dùng cho Admin Dashboard.
     *
     * ====================================================================
     * Sorted by Score DESC — Ứng viên tốt nhất lên đầu
     * ====================================================================
     * → Admin muốn thấy ứng viên phù hợp nhất trước.
     * → Sort by score DESC: 95 → 85 → 72 → 60 → ...
     * → Kết hợp Pageable: phân trang để không load quá nhiều dữ liệu.
     *
     * @param jobId ID của Job cần lấy kết quả
     * @param pageable Thông tin phân trang
     * @return Page<MatchResultResponse> — trang kết quả matching
     */
    public Page<MatchResultResponse> getMatchResultsByJob(Long jobId, Pageable pageable) {
        log.info("Lấy kết quả matching cho Job ID: {}", jobId);

        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy Job với ID: " + jobId));

        return matchResultRepository.findByJobOrderByScoreDesc(job, pageable)
                .map(this::mapToResponse);
    }

    /**
     * Lấy kết quả matching theo CV — dùng cho User xem kết quả CV của mình.
     *
     * @param cvFileId ID của CvFile
     * @return List<MatchResultResponse> — danh sách kết quả matching
     */
    public List<MatchResultResponse> getMatchResultsByCv(Long cvFileId) {
        log.info("Lấy kết quả matching cho CV ID: {}", cvFileId);

        CvFile cvFile = cvFileRepository.findById(cvFileId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy CV với ID: " + cvFileId));

        return matchResultRepository.findByCvFile(cvFile)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    // ====================================================================
    // PRIVATE HELPER METHOD
    // ====================================================================

    /**
     * Chuyển MatchResult entity → MatchResultResponse DTO.
     *
     * ====================================================================
     * Null-safe Navigation — Tránh NullPointerException
     * ====================================================================
     * → Khi truy cập nested object (cvFile.getUploadedBy().getFullName()),
     *   nếu uploadedBy là null → NullPointerException!
     *
     * → Giải pháp: kiểm tra null trước khi truy cập:
     *   result.getCvFile() != null ? result.getCvFile().getFileName() : null
     *
     * → Trong Java 8+, có thể dùng Optional:
     *   Optional.ofNullable(result.getCvFile())
     *           .map(CvFile::getFileName)
     *           .orElse(null)
     */
    private MatchResultResponse mapToResponse(MatchResult result) {
        return MatchResultResponse.builder()
                .id(result.getId())
                .score(result.getScore())
                .analysis(result.getAnalysis())
                .strengths(result.getStrengths())
                .weaknesses(result.getWeaknesses())
                .cvFileName(result.getCvFile() != null ? result.getCvFile().getFileName() : null)
                .cvFileId(result.getCvFile() != null ? result.getCvFile().getId() : null)
                .jobTitle(result.getJob() != null ? result.getJob().getTitle() : null)
                .jobId(result.getJob() != null ? result.getJob().getId() : null)
                .candidateName(result.getCvFile() != null && result.getCvFile().getUploadedBy() != null
                        ? result.getCvFile().getUploadedBy().getFullName() : null)
                .createdAt(result.getCreatedAt())
                .build();
    }
}
