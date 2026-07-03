// ==============================================================
// auth.js - Quản lý xác thực JWT ở Client-side
// ==============================================================

const API_BASE_URL = '/api';

/**
 * Lưu thông tin đăng nhập vào localStorage.
 */
function saveAuthSession(authResponse) {
    localStorage.setItem('jwt_token', authResponse.token);
    localStorage.setItem('user_email', authResponse.email);
    localStorage.setItem('user_name', authResponse.fullName);
    localStorage.setItem('user_role', authResponse.role);
}

/**
 * Đăng xuất: Xóa hết localStorage và chuyển hướng về /login.
 */
function logout() {
    localStorage.clear();
    window.location.href = '/login';
}

/**
 * Lấy JWT Token đã lưu.
 */
function getJwtToken() {
    return localStorage.getItem('jwt_token');
}

/**
 * Tạo headers chứa Authorization Bearer Token cho các API request.
 */
function getAuthHeaders(headers = {}) {
    const token = getJwtToken();
    return {
        ...headers,
        'Authorization': `Bearer ${token}`
    };
}

/**
 * Kiểm tra xác thực ở Client-side.
 *
 * Chạy hàm này ngay khi trang web vừa load để đảm bảo người dùng có quyền xem trang.
 *
 * @param {string} requiredRole - Quyền yêu cầu ('USER' hoặc 'ADMIN'). Nếu rỗng chỉ cần đăng nhập.
 */
function checkAuthentication(requiredRole = null) {
    const token = getJwtToken();
    const role = localStorage.getItem('user_role');

    // 1. Chưa đăng nhập
    if (!token) {
        window.location.href = '/login';
        return false;
    }

    // 2. Kiểm tra role nếu có yêu cầu
    if (requiredRole && role !== requiredRole) {
        if (role === 'ADMIN') {
            window.location.href = '/admin/dashboard';
        } else {
            window.location.href = '/user/upload';
        }
        return false;
    }

    // Hiển thị thông tin user lên giao diện nếu các element tồn tại
    document.addEventListener('DOMContentLoaded', () => {
        const userNameEl = document.getElementById('userNameDisplay');
        const userRoleEl = document.getElementById('userRoleDisplay');
        if (userNameEl) userNameEl.innerText = localStorage.getItem('user_name') || 'Guest';
        if (userRoleEl) userRoleEl.innerText = role || 'USER';
    });

    return true;
}

/**
 * Helper để hiển thị Toast thông báo.
 */
function showToast(message, type = 'success') {
    // Tạo container nếu chưa có
    let container = document.getElementById('toastContainer');
    if (!container) {
        container = document.createElement('div');
        container.id = 'toastContainer';
        container.className = 'toast-container';
        document.body.appendChild(container);
    }

    // Tạo toast
    const toast = document.createElement('div');
    toast.className = `toast toast-${type}`;
    toast.innerHTML = `
        <span class="toast-message">${message}</span>
    `;

    container.appendChild(toast);

    // Tự động xóa sau 3.5 giây
    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transform = 'translateY(-20px)';
        toast.style.transition = 'all 0.5s ease';
        setTimeout(() => {
            toast.remove();
        }, 500);
    }, 3500);
}
