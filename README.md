# CV Match - Hệ thống Lọc và So Khớp CV Thông Minh bằng AI

Hệ thống **CV Match** là một ứng dụng web kết hợp giữa **Java Spring Boot 3.x** và **Python AI Service (FastAPI + LangGraph)** để tự động hóa quy trình phân tích CV, trích xuất thông tin ứng viên và so khớp (matching) với mô tả công việc (Job Description - JD) thông qua các mô hình ngôn ngữ lớn (LLM) của **Groq API**.

---

## 🛠️ Kiến trúc Hệ thống

Hệ thống được thiết kế theo kiến trúc Microservices gồm 2 phần chính:
1. **Backend & Frontend Web Server (Java Spring Boot):**
   - Đảm nhận vai trò quản lý cơ sở dữ liệu, quản lý người dùng (xác thực bằng JWT & Spring Security), quản lý tin tuyển dụng (JD) và cung cấp giao diện người dùng Thymeleaf.
   - Giao diện Ứng viên (User): Nộp CV, theo dõi lịch sử ứng tuyển.
   - Giao diện Nhà tuyển dụng (Admin): Dashboard thống kê, tạo/quản lý JD, xem danh sách ứng viên đã nộp xếp hạng theo điểm so khớp và xem phân tích chi tiết của AI.
2. **AI Microservice (Python FastAPI + LangGraph):**
   - Cung cấp REST API nhận dữ liệu từ Spring Boot, tiến hành đọc file PDF (bằng `pdfplumber`), phân tích thông tin CV bằng LLM thông qua Groq API, và trả kết quả so khớp về cho Spring Boot.

---

## 🚀 Hướng Dẫn Cài Đặt và Chạy Dự Án

### Yêu Cầu Hệ Thống
- **Java:** JDK 17 trở lên.
- **Python:** Python 3.10 hoặc 3.11.
- **Database:** PostgreSQL (đang chạy cục bộ).
- **Maven** (đã cấu hình biến môi trường hoặc dùng Maven tích hợp trong IDE).

---

### 1. Cấu Hình Cơ Sở Dữ Liệu (PostgreSQL)
1. Khởi chạy PostgreSQL trên máy tính của bạn (mặc định cổng `5432`).
2. Tạo một Database mới tên là: `cv_match`.
3. Thông tin kết nối mặc định của dự án (được cấu hình trong [application.yml](src/main/resources/application.yml)):
   - **JDBC URL:** `jdbc:postgresql://localhost:5432/cv_match`
   - **Username:** `postgres`
   - **Password:** `123`
   *(Nếu tài khoản của bạn khác, hãy sửa lại trong file `src/main/resources/application.yml`)*

---

### 2. Chạy Python AI Service (FastAPI)
1. Mở Terminal và di chuyển vào thư mục dịch vụ AI:
   ```bash
   cd ai-service
   ```
2. Tạo môi trường ảo Python:
   ```bash
   python -m venv .venv
   ```
3. Kích hoạt môi trường ảo:
   - **Windows (PowerShell):**
     ```powershell
     .\.venv\Scripts\activate
     ```
   - **macOS / Linux:**
     ```bash
     source .venv/bin/activate
     ```
4. Cài đặt các thư viện cần thiết:
   ```bash
   pip install -r requirements.txt
   ```
5. Cấu hình file môi trường:
   - Tạo file `.env` nằm trong thư mục `ai-service/` với nội dung:
     ```env
     # Groq API Key - Đăng ký tại https://console.groq.com/
     GROQ_API_KEY=gsk_your_groq_api_key_here
     
     # Chọn LLM Model
     GROQ_MODEL=llama-3.3-70b-versatile
     ```
     *(Thay `gsk_your_groq_api_key_here` bằng Groq API Key hợp lệ của bạn).*
6. Khởi động AI Service:
   ```bash
   uvicorn main:app --reload
   ```
   *AI Service sẽ chạy tại địa chỉ: `http://localhost:8000`*

---

### 3. Chạy Backend Java (Spring Boot)
1. Mở thư mục gốc của dự án bằng các IDE (khuyên dùng **IntelliJ IDEA**).
2. Hãy chắc chắn IDE đang sử dụng đúng **JDK 17** để biên dịch dự án.
3. Khi khởi chạy lần đầu, Spring Boot sẽ:
   - Tự động chạy chế độ Hibernate `ddl-auto: update` để tạo cấu trúc các bảng trong cơ sở dữ liệu `cv_match`.
   - Chạy lớp khởi tạo `AdminUserInitializer.java` để:
     - Tạo tài khoản Admin mặc định: **`admin@cvmatch.com`** / mật khẩu **`admin123`**.
     - Tự động nạp (seed) một tin tuyển dụng mẫu: *"Kỹ sư phát triển phần mềm Backend (Java / Spring Boot)"* để bạn kiểm thử ngay lập tức.
4. Chạy dự án bằng cách click nút **Run** trên IDE (class `com.cvmatch.CvMatchApplication`) hoặc sử dụng dòng lệnh Maven:
   ```bash
   mvn spring-boot:run
   ```
   *Ứng dụng Web sẽ chạy tại địa chỉ: `http://localhost:8080`*

---

## 🔑 Tài Khoản Test Hệ Thống

1. **Giao diện Nhà tuyển dụng (Admin Dashboard):**
   - **URL:** `http://localhost:8080/login`
   - **Email:** `admin@cvmatch.com`
   - **Password:** `admin123`
2. **Giao diện Ứng viên (Candidate):**
   - **Đăng ký:** Truy cập `http://localhost:8080/register` để tạo tài khoản mới.
   - **Đăng nhập:** Sau khi đăng ký, đăng nhập để thực hiện nộp CV và xem lịch sử ứng tuyển.

---

## 📁 Cấu Trúc Các Thư Mục Chính

```text
cv_match/                      # Thư mục gốc dự án
├── ai-service/                # Dịch vụ Python AI (FastAPI)
│   ├── models/                # Schema dữ liệu & Prompt mẫu
│   ├── services/              # Workflow LangGraph & trích xuất văn bản PDF
│   ├── .env                   # Lưu cấu hình nhạy cảm (API Key) - không commit
│   ├── main.py                # Điểm khởi chạy của FastAPI
│   └── requirements.txt       # Danh sách thư viện Python cần dùng
│
├── src/main/java/com/cvmatch/ # Code nguồn Java Spring Boot
│   ├── client/                # REST Client gọi sang Python AI Service
│   ├── config/                # Cấu hình Security (JWT, Spring Security) & Startup Initializer
│   ├── controller/            # REST API & Page View Controllers
│   ├── entity/                # Định nghĩa các JPA Entities (User, Job, CvFile, MatchResult)
│   ├── repository/            # Giao tiếp cơ sở dữ liệu (Spring Data JPA)
│   └── service/               # Tầng xử lý logic nghiệp vụ (Business Logic Layer)
│
├── src/main/resources/        # Tài nguyên dự án Java
│   ├── templates/             # Giao diện Thymeleaf HTML (Auth, Admin, User)
│   └── application.yml        # Cấu hình hệ thống chính (Datasource, Port, JWT Secret)
│
└── sample_cvs/                # Thư mục chứa 3 file CV PDF mẫu để bạn test hệ thống
```
