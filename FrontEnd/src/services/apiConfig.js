import axios from 'axios';

const API_URL = process.env.REACT_APP_API_BASE_URL ? process.env.REACT_APP_API_BASE_URL + '/api' : 'http://localhost:9090/api';

// Cấu hình cơ bản cho axios
const api = axios.create({
  baseURL: API_URL,
  headers: {
    'Content-Type': 'application/json',
  },
});

// Thêm interceptor để đính kèm token với mỗi request
api.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('token');
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    } else {
      console.warn('No token found in localStorage!');
    }
    return config;
  },
  (error) => {
    return Promise.reject(error);
  }
);

// Thêm interceptor để xử lý các lỗi phản hồi (như token hết hạn)
api.interceptors.response.use(
  (response) => {
    return response;
  },
  (error) => {
    if (error.response) {
      const { status } = error.response;
      
      console.error(`API request failed (HTTP ${status}).`);

      // Xử lý lỗi 401 - Unauthorized
      if (status === 401) {
        console.error('Authentication Error: Token expired or invalid');
        localStorage.removeItem('token');
        window.location.href = '/auth/sign-in';
      }
    } else if (error.request) {
      // Yêu cầu đã được tạo nhưng không nhận được phản hồi
      console.error('Network Error: No response received.');
    } else {
      // Lỗi khác
      console.error('Error during request setup.');
    }
    
    return Promise.reject(error);
  }
);

export default api; 
