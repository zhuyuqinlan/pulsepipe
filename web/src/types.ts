// 后端 API 契约类型定义（与后端严格对齐）

export interface MqttStats {
  connected: boolean
  messagesReceived: number
  parseErrors: number
  enqueued: number
  queueDropped: number
  published: number
  publishErrors: number
  queueSize: number
}

export interface PublisherStats {
  sent: number
  failed: number
}

export interface ConsumerStats {
  batchesProcessed: number
  eventsProcessed: number
  malformed: number
  retries: number
  droppedBatches: number
}

export interface PipelineHealth {
  status: string // "UP" | "DEGRADED"
  mqtt: MqttStats
  kafkaProducer: PublisherStats
  kafkaConsumer: ConsumerStats
  database: string // "UP" | "DOWN"
  rustfs: { status: string; endpoint?: string; bucket?: string; error?: string }
}

export interface EventItem {
  eventId: string
  deviceId: string
  eventType: string
  timestamp: number
  payload: Record<string, unknown>
}

export interface ThroughputPoint {
  bucket: number
  count: number
  deviceCount: number
}

export interface DeviceRankItem {
  deviceId: string
  count: number
  lastSeen: number
  avgTemperature: number | null
}

export interface EventTypeStat {
  eventType: string
  count: number
}

export interface DashboardStats {
  totalEvents: number
  allTimeEvents: number
  activeDevices: number
  avgTemperature: number | null
  avgPressure: number | null
  eventsPerSecond: number
}

export interface DashboardOverview {
  timestamp: number
  windowMinutes: number
  health: PipelineHealth
  stats: DashboardStats
  throughput: ThroughputPoint[]
  topDevices: DeviceRankItem[]
  eventTypes: EventTypeStat[]
  recentEvents: EventItem[]
}

// 注入事件请求体
export interface InjectEventRequest {
  deviceId: string
  payload: Record<string, unknown>
}

// 节点健康等级
export type NodeLevel = 'up' | 'warn' | 'down' | 'idle'
