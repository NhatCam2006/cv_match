import logging
from fastapi import FastAPI, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from models.schemas import MatchRequest, MatchResponse
from services.matching_engine import run_matching_workflow

# Cấu hình logging
logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s - %(name)s - %(levelname)s - %(message)s"
)
logger = logging.getLogger(__name__)

# Khởi tạo ứng dụng FastAPI
app = FastAPI(
    title="CV Match AI Service",
    description="Microservice phân tích CV và so khớp JD sử dụng LangChain và LangGraph",
    version="1.0.0"
)

# Cấu hình CORS để cho phép Spring Boot gọi API
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],  # Trong thực tế nên giới hạn chỉ IP của Spring Boot app
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

@app.get("/")
def read_root():
    return {
        "status": "UP",
        "service": "CV Match AI Service (Python FastAPI + LangGraph)",
        "message": "AI service đã sẵn sàng nhận request từ Spring Boot!"
    }

@app.post("/api/match", response_model=MatchResponse)
def match_cv(request: MatchRequest):
    """
    API endpoint nhận CV và JD từ Spring Boot, chạy LangGraph workflow,
    và trả về kết quả điểm cùng phân tích chi tiết.
    """
    logger.info(f"Nhận request matching cho CV: {request.cvText[:50]}...")
    
    try:
        # Chạy workflow LangGraph
        result = run_matching_workflow(
            cv_path_or_text=request.cvText,
            job_description=request.jobDescription,
            job_requirements=request.jobRequirements
        )
        
        logger.info(f"Matching hoàn tất. Score: {result['score']}")
        
        # Đảm bảo các trường strengths, weaknesses, analysis là string để khớp với MatchResponse schema
        strengths_val = result.get("strengths", "")
        if isinstance(strengths_val, list):
            strengths_val = "\n".join(strengths_val)
        elif not strengths_val:
            strengths_val = ""
            
        weaknesses_val = result.get("weaknesses", "")
        if isinstance(weaknesses_val, list):
            weaknesses_val = "\n".join(weaknesses_val)
        elif not weaknesses_val:
            weaknesses_val = ""
            
        analysis_val = result.get("analysis", "")
        if isinstance(analysis_val, list):
            analysis_val = "\n".join(analysis_val)
        elif not analysis_val:
            analysis_val = ""
            
        return MatchResponse(
            score=result["score"],
            analysis=analysis_val,
            strengths=strengths_val,
            weaknesses=weaknesses_val
        )
        
    except ValueError as ve:
        logger.error(f"Lỗi tham số đầu vào: {ve}")
        raise HTTPException(status_code=400, detail=str(ve))
    except Exception as e:
        logger.error(f"Lỗi hệ thống khi xử lý matching: {e}", exc_info=True)
        raise HTTPException(
            status_code=500,
            detail=f"Lỗi hệ thống AI service: {str(e)}"
        )

if __name__ == "__main__":
    import uvicorn
    # Chạy service trên cổng 8000
    uvicorn.run("main:app", host="0.0.0.0", port=8000, reload=True)
