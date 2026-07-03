import os
from dotenv import load_dotenv
from langchain_groq import ChatGroq

# Load environment variables từ file .env (sử dụng override=True để ghi đè các biến môi trường cũ của hệ thống)
load_dotenv(override=True)

GROQ_API_KEY = os.getenv("GROQ_API_KEY")
GROQ_MODEL = os.getenv("GROQ_MODEL", "llama-3.1-70b-versatile")

def get_llm(temperature=0.0):
    """
    Khởi tạo và trả về instance ChatGroq LLM.
    
    - temperature = 0.0: Đảm bảo câu trả lời của AI mang tính nhất quán và logic,
      không mang tính sáng tạo (rất quan trọng khi phân tích CV).
    """
    if not GROQ_API_KEY or GROQ_API_KEY == "YOUR_GROQ_API_KEY_HERE":
        raise ValueError("LỖI: Chưa cấu hình GROQ_API_KEY trong file .env!")
        
    return ChatGroq(
        groq_api_key=GROQ_API_KEY,
        model_name=GROQ_MODEL,
        temperature=temperature
    )
