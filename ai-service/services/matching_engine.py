import json
import logging
from typing import TypedDict, Dict, Any
from langgraph.graph import StateGraph, END
from services.pdf_parser import extract_text_from_pdf
from config import get_llm
from models.prompts import MATCH_PROMPT, STRUCTURED_MATCH_PROMPT

logger = logging.getLogger(__name__)

# Định nghĩa State của Graph sử dụng TypedDict
class MatchingState(TypedDict):
    # Inputs
    cv_path_or_text: str
    job_description: str
    job_requirements: str
    
    # Intermediate variables
    cv_text: str
    cv_profile: str
    jd_profile: str
    
    # Outputs
    score: float
    analysis: str
    strengths: str
    weaknesses: str

# Node 1: Trích xuất text từ file PDF
def parse_pdf_node(state: MatchingState) -> Dict[str, Any]:
    logger.info("LangGraph Node 1: parse_pdf_node đang chạy...")
    cv_text = extract_text_from_pdf(state["cv_path_or_text"])
    return {"cv_text": cv_text}

# Node 2: Trích xuất thông tin kỹ năng/kinh nghiệm từ CV
def extract_info_node(state: MatchingState) -> Dict[str, Any]:
    logger.info("LangGraph Node 2: extract_info_node đang chạy...")
    llm = get_llm()
    prompt = f"""
    Hãy phân tích nội dung CV dưới đây và trích xuất ra một bản tóm tắt có cấu trúc bao gồm:
    1. Kỹ năng kỹ thuật (Hard Skills, Programming languages, Frameworks, Databases...)
    2. Số năm kinh nghiệm làm việc thực tế và các dự án chính.
    3. Trình độ học vấn & Chứng chỉ.
    
    CV CONTENT:
    {state["cv_text"]}
    
    Tóm tắt ngắn gọn, tập trung vào kỹ năng chuyên môn:
    """
    response = llm.invoke(prompt)
    return {"cv_profile": response.content}

# Node 3: Phân tích các kỹ năng/kinh nghiệm yêu cầu trong JD
def analyze_jd_node(state: MatchingState) -> Dict[str, Any]:
    logger.info("LangGraph Node 3: analyze_jd_node đang chạy...")
    llm = get_llm()
    prompt = f"""
    Hãy phân tích Mô tả công việc (Job Description) và Yêu cầu công việc dưới đây.
    Trích xuất ra danh sách các kỹ năng bắt buộc (Must-have), kỹ năng ưu tiên (Nice-to-have) và số năm kinh nghiệm tối thiểu yêu cầu.
    
    JOB DESCRIPTION:
    {state["job_description"]}
    
    JOB REQUIREMENTS:
    {state["job_requirements"]}
    
    Tóm tắt ngắn gọn:
    """
    response = llm.invoke(prompt)
    return {"jd_profile": response.content}

# Pydantic Schema để ép kiểu đầu ra cho ChatGroq (Structured Output)
from pydantic import BaseModel, Field

class MatchOutputSchema(BaseModel):
    score: float = Field(..., description="Điểm số phù hợp của ứng viên đối với JD, thang điểm 100")
    analysis: str = Field(..., description="Phân tích tổng quan ngắn gọn sự phù hợp")
    strengths: str = Field(..., description="Các điểm mạnh của ứng viên, phân tách bằng dấu xuống dòng \\n")
    weaknesses: str = Field(..., description="Các điểm yếu hoặc kỹ năng còn thiếu, phân tách bằng dấu xuống dòng \\n")

# Node 4: Thực hiện so khớp (Matching) và tính điểm
def match_score_node(state: MatchingState) -> Dict[str, Any]:
    logger.info("LangGraph Node 4: match_score_node đang chạy...")
    llm = get_llm()
    
    # 1. THỬ SỬ DỤNG STRUCTURED OUTPUT (Được khuyến nghị cao vì cực kỳ ổn định)
    try:
        logger.info("Đang gọi AI bằng Structured Output (Function Calling)...")
        structured_prompt = STRUCTURED_MATCH_PROMPT.format(
            job_description=state["jd_profile"],
            job_requirements=state["job_requirements"],
            cv_text=state["cv_profile"]
        )
        
        structured_llm = llm.with_structured_output(MatchOutputSchema)
        response = structured_llm.invoke(structured_prompt)
        
        # Xử lý kết quả trả về (hỗ trợ cả dict và Pydantic object dựa theo phiên bản LangChain)
        if isinstance(response, dict):
            score_val = response.get("score", 0.0)
            analysis_val = response.get("analysis", "")
            strengths_val = response.get("strengths", "")
            weaknesses_val = response.get("weaknesses", "")
        else:
            score_val = getattr(response, "score", 0.0)
            analysis_val = getattr(response, "analysis", "")
            strengths_val = getattr(response, "strengths", "")
            weaknesses_val = getattr(response, "weaknesses", "")

        # Chuyển đổi list sang string nếu AI trả về list
        if isinstance(strengths_val, list):
            strengths_val = "\n".join(strengths_val)
        if isinstance(weaknesses_val, list):
            weaknesses_val = "\n".join(weaknesses_val)

        logger.info(f"Structured LLM thành công! Score: {score_val}")
        return {
            "score": float(score_val),
            "analysis": str(analysis_val),
            "strengths": str(strengths_val),
            "weaknesses": str(weaknesses_val)
        }
    except Exception as e:
        logger.warn(f"Lỗi khi dùng structured output: {e}. Đang chuyển sang chế độ phân tích cú pháp thủ công (Manual Parser)...")
        
        # 2. FALLBACK: PHÂN TÍCH CÚ PHÁP THỦ CÔNG (Nếu môi trường/thư viện không hỗ trợ)
        prompt = MATCH_PROMPT.format(
            job_description=state["jd_profile"],
            job_requirements=state["job_requirements"],
            cv_text=state["cv_profile"]
        )
        response = llm.invoke(prompt)
        content = response.content.strip()
        
        # Làm sạch chuỗi markdown code block
        if content.startswith("```json"):
            content = content[7:]
        if content.endswith("```"):
            content = content[:-3]
        content = content.strip()
        
        try:
            # Sử dụng strict=False để chấp nhận các ký tự điều khiển trong chuỗi JSON do LLM trả về
            match_data = json.loads(content, strict=False)
            
            # Xử lý an toàn trường score
            score_val = match_data.get("score", 0.0)
            if isinstance(score_val, str):
                score_val = score_val.replace("%", "").strip()
            try:
                score_float = float(score_val)
            except (ValueError, TypeError):
                score_float = 50.0
                
            # Xử lý strengths nếu AI trả về dạng list
            strengths_val = match_data.get("strengths", "")
            if isinstance(strengths_val, list):
                strengths_val = "\n".join(strengths_val)
                
            # Xử lý weaknesses nếu AI trả về dạng list
            weaknesses_val = match_data.get("weaknesses", "")
            if isinstance(weaknesses_val, list):
                weaknesses_val = "\n".join(weaknesses_val)
                
            return {
                "score": score_float,
                "analysis": match_data.get("analysis", ""),
                "strengths": strengths_val,
                "weaknesses": weaknesses_val
            }
        except Exception as ex:
            logger.error(f"Lỗi phân tích cú pháp JSON thủ công: {ex}. Output gốc: {content}")
            # Trả về kết quả mặc định thay vì crash luồng
            return {
                "score": 10.0,
                "analysis": "Không thể phân tích phản hồi tự động từ AI do lỗi cú pháp JSON. Vui lòng thử lại.",
                "strengths": "- Không thể phân tích",
                "weaknesses": "- Không thể phân tích"
            }

# Khởi tạo và xây dựng đồ thị LangGraph
def build_matching_workflow():
    workflow = StateGraph(MatchingState)
    
    # Thêm các Nodes vào workflow
    workflow.add_node("parse_pdf", parse_pdf_node)
    workflow.add_node("extract_info", extract_info_node)
    workflow.add_node("analyze_jd", analyze_jd_node)
    workflow.add_node("match_score", match_score_node)
    
    # Thiết lập các Edges (luồng chạy tuần tự)
    workflow.set_entry_point("parse_pdf")
    workflow.add_edge("parse_pdf", "extract_info")
    workflow.add_edge("extract_info", "analyze_jd")
    workflow.add_edge("analyze_jd", "match_score")
    workflow.add_edge("match_score", END)
    
    # Compile graph
    return workflow.compile()

# Tạo instance workflow đã compile
matching_workflow = build_matching_workflow()

def run_matching_workflow(cv_path_or_text: str, job_description: str, job_requirements: str) -> Dict[str, Any]:
    """
    Chạy workflow LangGraph để match CV với Job.
    """
    initial_state = {
        "cv_path_or_text": cv_path_or_text,
        "job_description": job_description,
        "job_requirements": job_requirements,
        "cv_text": "",
        "cv_profile": "",
        "jd_profile": "",
        "score": 0.0,
        "analysis": "",
        "strengths": "",
        "weaknesses": ""
    }
    
    # Thực thi workflow
    final_state = matching_workflow.invoke(initial_state)
    
    return {
        "score": final_state.get("score", 0.0),
        "analysis": final_state.get("analysis", ""),
        "strengths": final_state.get("strengths", ""),
        "weaknesses": final_state.get("weaknesses", "")
    }
