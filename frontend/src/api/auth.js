// 认证模块 API
import request from '@/utils/request'

export function register(data) {
  return request.post('/auth/register', data)
}

export function login(data) {
  return request.post('/auth/login', data)
}

export function refresh(refreshToken) {
  const headers = refreshToken ? { 'X-Refresh-Token': refreshToken } : {}
  return request.post('/auth/refresh', null, { headers })
}

export function logout(refreshToken) {
  const headers = refreshToken ? { 'X-Refresh-Token': refreshToken } : {}
  return request.post('/auth/logout', null, { headers })
}

export function getMe() {
  return request.get('/auth/me')
}
