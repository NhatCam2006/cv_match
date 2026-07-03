package com.cvmatch.service;

import com.cvmatch.dto.response.CvFileResponse;
import com.cvmatch.dto.response.MatchResultResponse;
import com.cvmatch.entity.CvFile;
import com.cvmatch.entity.Job;
import com.cvmatch.entity.User;
import com.cvmatch.enums.CvStatus;
import com.cvmatch.repository.CvFileRepository;
import com.cvmatch.repository.JobRepository;
import com.cvmatch.repository.UserRepository;
import com.cvmatch.util.FileUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Service quản lý nghiệp vụ upload và xử lý CV.
 *
 * ====================================================================
 * Workflow Upload CV
 * ====================================================================
 * Luồng xử lý khi user upload CV:
 *
 *   1. User gửi file PDF + jobId
 *        ↓
 *   2. Validate file (PDF, <= 5MB)
 *        ↓
 *   3. Lưu file vào ổ đĩa (FileUtil)
 *        ↓
 *   4. Tạo CvFile entity (status = PENDING)
 *        ↓
 *   5. Lưu entity vào database
 *        ↓
 *   6. Gọi MatchService.matchCvWithJob() — trigger AI matching
 *        ↓
 *   7. Trả về CvFileResponse cho client
 *
 * ====================================================================
 * Service Orchestration Pattern
 * ====================================================================
 * → CvService là "orchestrator" (người điều phối):
 *   - Gọi FileUtil để xử lý file
 *   - Gọi Repository để lưu DB
 *   - Gọi MatchService để trigger AI matching
 *
 * → Mỗi component chỉ lo 1 việc (Single Responsibility):
 *   - FileUtil: chỉ lo file I/O
 *   - Repository: chỉ lo database
 *   - AiServiceClient: chỉ lo gọi AI service
 *   - CvService: điều phối tất cả ← class này
 *
 * Đây là ví dụ tốt về Separation of Concerns trong Spring Boot.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class CvService {

    private final CvFileRepository cvFileRepository;
    private final UserRepository userRepository;
    private final JobRepository jobRepository;
    private final FileUtil fileUtil;
    private final MatchService matchService;

    /**
     * Upload CV và trigger quá trình matching với job.
     *
     * ====================================================================
     * @Transactional cho Upload — Xử lý đặc biệt
     * ====================================================================
     * → Vấn đề: method này vừa lưu FILE (ổ đĩa) vừa lưu DB.
     * → @Transactional chỉ rollback DATABASE, KHÔNG rollback FILE!
     *
     * Kịch bản lỗi:
     *   1. Lưu file thành công ✅
     *   2. Lưu DB thất bại ❌ → @Transactional rollback DB
     *   3. Nhưng file VẪN CÒN trên ổ đĩa! → "orphan file" (file mồ côi)
     *
     * Giải pháp trong production:
     * → Dùng try-catch: nếu DB lỗi → xóa file đã lưu (compensating action)
     * → Hoặc dùng event listener: @TransactionalEventListener(phase = AFTER_ROLLBACK)
     * → Hoặc chạy scheduled job dọn file mồ côi định kỳ
     *
     * Trong project này, đơn giản hóa bằng try-catch.
     *
     * @param file MultipartFile — file CV (PDF) từ HTTP request
     * @param jobId ID của job mà CV ứng tuyển
     * @param userEmail Email của user đang đăng nhập
     * @return CvFileResponse — thông tin CV đã upload
     */
    @Transactional
    public CvFileResponse uploadCv(MultipartFile file, Long jobId, String userEmail) {
        log.info("Upload CV cho job ID: {}, bởi user: {}", jobId, userEmail);

        // Bước 1: Tìm user và job trong database
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy user: " + userEmail));

        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy job với ID: " + jobId));

        // Biến lưu đường dẫn file (dùng trong catch để cleanup nếu lỗi)
        String savedFilePath = null;

        try {
            // Bước 2: Validate và lưu file mới vào ổ đĩa
            savedFilePath = fileUtil.saveFile(file);

            // Kiểm tra xem User đã từng nộp CV cho Job này chưa
            java.util.Optional<CvFile> existingCvOpt = cvFileRepository.findByUploadedByAndJob(user, job);
            CvFile cvFile;
            
            if (existingCvOpt.isPresent()) {
                // ========== CẬP NHẬT (GHI ĐÈ) ==========
                cvFile = existingCvOpt.get();
                String oldFilePath = cvFile.getFilePath();
                
                // Cập nhật thông tin file mới
                cvFile.setFileName(new java.io.File(savedFilePath).getName());
                cvFile.setOriginalName(file.getOriginalFilename());
                cvFile.setFilePath(savedFilePath);
                cvFile.setFileSize(file.getSize());
                cvFile.setStatus(CvStatus.PENDING);
                cvFile.setUploadedAt(java.time.LocalDateTime.now());
                
                // Xóa file vật lý cũ trên ổ đĩa để giải phóng dung lượng
                if (oldFilePath != null) {
                    try {
                        fileUtil.deleteFile(oldFilePath);
                        log.info("Đã xóa file CV cũ thành công: {}", oldFilePath);
                    } catch (Exception e) {
                        log.warn("Không thể xóa file CV cũ: {}, lỗi: {}", oldFilePath, e.getMessage());
                    }
                }
            } else {
                // ========== TẠO MỚI ==========
                String originalFileName = file.getOriginalFilename();
                String uuidFileName = new java.io.File(savedFilePath).getName();

                cvFile = CvFile.builder()
                        .fileName(uuidFileName)
                        .originalName(originalFileName)
                        .filePath(savedFilePath)
                        .fileSize(file.getSize())
                        .status(CvStatus.PENDING)
                        .uploadedBy(user)
                        .job(job)
                        .build();
            }

            // Bước 4: Lưu entity vào database (Hibernate tự động INSERT hoặc UPDATE)
            CvFile savedCvFile = cvFileRepository.save(cvFile);
            log.info("Đã lưu CV ID: {}, file: {}", savedCvFile.getId(), savedFilePath);

            // Bước 5: Trigger AI matching (gọi MatchService)
            // matchCvWithJob() sẽ gọi AI Service → tạo MatchResult
            try {
                matchService.matchCvWithJob(savedCvFile.getId(), jobId);
                log.info("Đã trigger matching cho CV ID: {}, Job ID: {}", savedCvFile.getId(), jobId);
            } catch (Exception e) {
                // Matching thất bại KHÔNG nên rollback upload
                // CV vẫn lưu thành công, có thể retry matching sau
                log.warn("Matching thất bại cho CV ID: {}, sẽ retry sau. Lỗi: {}",
                        savedCvFile.getId(), e.getMessage());
            }

            // Bước 6: Chuyển entity → DTO response
            return mapToResponse(savedCvFile);

        } catch (Exception e) {
            /*
             * Compensating Action — Dọn file nếu lưu DB thất bại.
             * → File đã lưu trên đĩa nhưng DB bị lỗi → xóa file "mồ côi".
             * → Đây là pattern phổ biến khi kết hợp file I/O + database.
             */
            if (savedFilePath != null) {
                log.warn("Lỗi khi lưu DB, xóa file đã upload: {}", savedFilePath);
                fileUtil.deleteFile(savedFilePath);
            }
            throw new RuntimeException("Upload CV thất bại: " + e.getMessage(), e);
        }
    }

    /**
     * Lấy danh sách CV của user hiện tại.
     *
     * → User chỉ thấy CV của CHÍNH MÌNH (không thấy CV người khác).
     * → Đây là ví dụ "data-level authorization" — kiểm soát quyền ở mức dữ liệu.
     *
     * @param userEmail Email của user đang đăng nhập
     * @return Danh sách CvFileResponse
     */
    public List<CvFileResponse> getMyCvFiles(String userEmail) {
        log.info("Lấy danh sách CV của user: {}", userEmail);

        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy user: " + userEmail));

        return cvFileRepository.findByUploadedBy(user)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Lấy kết quả matching của 1 CV cụ thể.
     *
     * → Kiểm tra CV thuộc về user hiện tại (authorization).
     * → Gọi MatchService để lấy kết quả.
     *
     * @param cvFileId ID của CvFile cần lấy kết quả
     * @param userEmail Email của user đang đăng nhập
     * @return Danh sách MatchResultResponse
     */
    public List<MatchResultResponse> getCvResults(Long cvFileId, String userEmail) {
        log.info("Lấy kết quả matching của CV ID: {}, user: {}", cvFileId, userEmail);

        // Kiểm tra CV tồn tại
        CvFile cvFile = cvFileRepository.findById(cvFileId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy CV với ID: " + cvFileId));

        // Kiểm tra CV thuộc về user hiện tại (security check)
        if (!cvFile.getUploadedBy().getEmail().equals(userEmail)) {
            throw new RuntimeException("Bạn không có quyền xem CV này");
        }

        return matchService.getMatchResultsByCv(cvFileId);
    }

    // ====================================================================
    // PRIVATE HELPER METHOD
    // ====================================================================

    /**
     * Chuyển CvFile entity → CvFileResponse DTO.
     */
    private CvFileResponse mapToResponse(CvFile cvFile) {
        return CvFileResponse.builder()
                .id(cvFile.getId())
                .fileName(cvFile.getFileName())
                .filePath(cvFile.getFilePath())
                .fileSize(cvFile.getFileSize())
                .status(cvFile.getStatus().name())
                .uploadedByName(cvFile.getUploadedBy() != null ? cvFile.getUploadedBy().getFullName() : null)
                .jobTitle(cvFile.getJob() != null ? cvFile.getJob().getTitle() : null)
                .jobId(cvFile.getJob() != null ? cvFile.getJob().getId() : null)
                .uploadedAt(cvFile.getUploadedAt())
                .build();
    }
}
