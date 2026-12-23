import axios, { type AxiosError } from 'axios'
import type { DashboardOverview, EventItem, InjectEventRequest } from '@/types'

// 接口基础地址：VITE_API_BASE 为空时走相对路径（由 Vite proxy 转发 /api）
const baseURL = import.meta.env.VITE_API_BASE ?? ''

const http = axios.create({
  baseURL,
  timeout: 12000,
  headers: { 'Content-Type': 'application/json' }
})

// 统一错误信息提取
export function extractError(err: unknown): string {
  const e = err as AxiosError<{ message?: string; error?: string }>
  if (e?.response) {
    const data = e.response.data
    const msg = data?.message || data?.error
    return `HTTP ${e.response.status}${msg ? ` · ${msg}` : ''}`
  }
  if (e?.code === 'ECONNABORTED') return '请求超时'
  if (e?.message) return e.message
  return '未知错误'
}

/** 拉取大屏总览数据 */
export async function fetchOverview(windowMinutes: number): Promise<DashboardOverview> {
  const { data } = await http.get<DashboardOverview>('/api/dashboard/overview', {
    params: { windowMinutes }
  })
  return data
}

/** 拉取最新事件流，可按设备过滤 */
export async function fetchEvents(deviceId?: string, limit = 30): Promise<EventItem[]> {
  const { data } = await http.get<EventItem[]>('/api/events', {
    params: deviceId ? { deviceId, limit } : { limit }
  })
  return Array.isArray(data) ? data : []
}

/** 手动注入一条事件，返回 202 受理结果 */
export async function injectEvent(body: InjectEventRequest): Promise<EventItem> {
  const { data } = await http.post<EventItem>('/api/events', body)
  return data
}
