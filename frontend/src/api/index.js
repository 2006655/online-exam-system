import axios from 'axios'
import { ElMessage } from 'element-plus'

const http = axios.create({
  baseURL: '/api',
  timeout: 30000
})

http.interceptors.request.use((config) => {
  const token = localStorage.getItem('exam_token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (response) => {
    if (response.config.responseType === 'blob') {
      return response
    }
    const body = response.data
    if (body && body.code !== 200) {
      ElMessage.error(body.message || '请求失败')
      return Promise.reject(new Error(body.message))
    }
    return body.data
  },
  (error) => {
    const status = error.response?.status
    const message = error.response?.data?.message || error.message
    if (status === 401) {
      localStorage.removeItem('exam_token')
      localStorage.removeItem('exam_user')
      if (!location.hash.includes('/login')) {
        location.hash = '#/login'
      }
      ElMessage.error('登录已失效，请重新登录')
    } else if (status === 403) {
      ElMessage.error('没有权限执行该操作')
    } else {
      ElMessage.error(message || '请求失败')
    }
    return Promise.reject(error)
  }
)

export const api = {
  login: (data) => http.post('/auth/login', data),
  logout: () => http.post('/auth/logout'),
  me: () => http.get('/auth/me'),

  categories: () => http.get('/categories'),
  createCategory: (data) => http.post('/categories', data),
  updateCategory: (id, data) => http.put(`/categories/${id}`, data),
  deleteCategory: (id) => http.delete(`/categories/${id}`),

  questions: (params) => http.get('/questions', { params }),
  question: (id) => http.get(`/questions/${id}`),
  createQuestion: (data) => http.post('/questions', data),
  updateQuestion: (id, data) => http.put(`/questions/${id}`, data),
  deleteQuestion: (id) => http.delete(`/questions/${id}`),
  importQuestions: (formData) =>
    http.post('/questions/import', formData, { headers: { 'Content-Type': 'multipart/form-data' } }),
  questionTemplate: () => http.get('/questions/template', { responseType: 'blob' }),

  papers: (params) => http.get('/papers', { params }),
  paper: (id) => http.get(`/papers/${id}`),
  composePaper: (data) => http.post('/papers/compose', data),
  randomPaper: (data) => http.post('/papers/random', data),
  publishPaper: (id) => http.post(`/papers/${id}/publish`),
  closePaper: (id) => http.post(`/papers/${id}/close`),
  deletePaper: (id) => http.delete(`/papers/${id}`),

  availableExams: (params) => http.get('/exams/available', { params }),
  startExam: (paperId) => http.post(`/exams/${paperId}/start`),
  resumeExam: (recordId) => http.get(`/exams/sessions/${recordId}`),
  saveAnswer: (recordId, data) => http.put(`/exams/sessions/${recordId}/answers`, data),
  submitExam: (data) => http.post('/exams/submit', data),
  myRecords: (params) => http.get('/exams/records', { params }),
  result: (recordId) => http.get(`/exams/records/${recordId}/result`),

  gradingRecords: (params) => http.get('/grading/records', { params }),
  gradingDetail: (recordId) => http.get(`/grading/records/${recordId}`),
  aiRegrade: (recordId) => http.post(`/grading/records/${recordId}/ai-regrade`),
  manualGrade: (recordId, data) => http.post(`/grading/records/${recordId}/manual`, data),

  overview: () => http.get('/statistics/overview'),

  practiceQuestions: (params) => http.get('/practice/questions', { params }),
  practiceAnswer: (data) => http.post('/practice/answers', data),
  practiceStats: () => http.get('/practice/stats'),
  statistics: (params) => http.get('/statistics/exams', { params }),
  exportStatistics: (paperId) =>
    http.get('/statistics/export', { params: { paperId }, responseType: 'blob' }),
  exportRecords: (paperId) =>
    http.get('/statistics/records/export', { params: { paperId }, responseType: 'blob' }),

  uploadImage: (formData) =>
    http.post('/files/images', formData, { headers: { 'Content-Type': 'multipart/form-data' } })
}

export function downloadBlob(blob, filename) {
  const url = window.URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  link.click()
  window.URL.revokeObjectURL(url)
}

export default http