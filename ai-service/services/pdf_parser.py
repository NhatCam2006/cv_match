import os
import pypdf
import pdfplumber
import logging

logger = logging.getLogger(__name__)

def extract_text_from_pdf(file_path_or_text: str) -> str:
    """
    Trích xuất text từ file PDF.
    
    Nếu file_path_or_text là một đường dẫn file tồn tại → đọc PDF.
    Nếu không → coi nó là text thuần và trả về luôn.
    """
    # Nếu không phải file path tồn tại trên ổ đĩa, trả về luôn
    if not os.path.exists(file_path_or_text):
        logger.info("cvText không phải là đường dẫn file hợp lệ. Coi như text thuần.")
        return file_path_or_text

    logger.info(f"Phát hiện file path: {file_path_or_text}. Tiến hành trích xuất text từ PDF.")
    
    extracted_text = ""
    
    # Ưu tiên dùng pdfplumber vì trích xuất text chính xác hơn đối với dạng bảng cột
    try:
        with pdfplumber.open(file_path_or_text) as pdf:
            for page in pdf.pages:
                text = page.extract_text()
                if text:
                    extracted_text += text + "\n"
        
        if extracted_text.strip():
            logger.info("Trích xuất bằng pdfplumber thành công.")
            return extracted_text
            
    except Exception as e:
        logger.warning(f"Lỗi khi đọc bằng pdfplumber: {e}. Thử chuyển sang pypdf.")

    # Fallback sang pypdf
    try:
        with open(file_path_or_text, 'rb') as f:
            reader = pypdf.PdfReader(f)
            for page in reader.pages:
                text = page.extract_text()
                if text:
                    extracted_text += text + "\n"
                    
        if extracted_text.strip():
            logger.info("Trích xuất bằng pypdf thành công.")
            return extracted_text
            
    except Exception as e:
        logger.error(f"Lỗi khi đọc bằng pypdf: {e}")

    raise ValueError(f"Không thể đọc hoặc trích xuất dữ liệu từ file PDF: {file_path_or_text}")
