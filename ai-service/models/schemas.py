from pydantic import BaseModel, Field
from typing import List, Optional

class MatchRequest(BaseModel):
    """
    Schema nhận request từ Spring Boot.
    
    Lưu ý: cvText ở đây chứa đường dẫn file PDF trên ổ đĩa.
    """
    cvText: str = Field(..., description="Đường dẫn tuyệt đối đến file PDF hoặc nội dung text của CV")
    jobDescription: str = Field(..., description="Mô tả công việc (JD)")
    jobRequirements: str = Field(..., description="Yêu cầu công việc (requirements)")

class MatchResponse(BaseModel):
    """
    Schema trả kết quả về cho Spring Boot.
    
    Phải khớp chính xác các field trong com.cvmatch.client.AiServiceClient.AiMatchResponse!
    """
    score: float = Field(..., description="Điểm phù hợp từ 0 đến 100")
    analysis: str = Field(..., description="Phân tích tổng quan sự phù hợp")
    strengths: str = Field(..., description="Các điểm mạnh của ứng viên đối với Job này")
    weaknesses: str = Field(..., description="Các điểm yếu hoặc thiếu sót của ứng viên")
