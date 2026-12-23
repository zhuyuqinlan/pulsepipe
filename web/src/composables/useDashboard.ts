import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { extractError, fetchEvents, fetchOverview, injectEvent } from '@/api/client'
import type { DashboardOverview, EventItem, InjectEventRequest } from '@/types'

export const WINDOW_OPTIONS = [
  { label: '15分钟', value: 15 },
  { label: '30分钟', value: 30 },
  { label: '1小时', value: 60 },
  { label: '6小时', value: 360 }
]

const OVERVIEW_INTERVAL = 3000 // 总览轮询 3 秒
const STREAM_INTERVAL = 2500 // 事件流轮询 2.5 秒

/**
 * 大屏核心数据管理：总览轮询 + 事件流轮询 + 设备筛选 + 手动注入
 */
export function useDashboard() {
  const windowMinutes = ref<number>(30)
  const autoRefresh = ref<boolean>(true)

  const overview = ref<DashboardOverview | null>(null)
  const loading = ref<boolean>(true)
  const error = ref<string | null>(null)
  const lastUpdated = ref<number>(0)
  const now = ref<number>(Date.now())

  const events = ref<EventItem[]>([])
  const streamError = ref<string | null>(null)
  const selectedDevice = ref<string | null>(null)
  const highlightedIds = ref<Set<string>>(new Set())
  const activeEvent = ref<EventItem | null>(null)

  const injecting = ref<boolean>(false)

  let overviewTimer: number | null = null
  let streamTimer: number | null = null
  let clockTimer: number | null = null
  let inFlightOverview = false
  let inFlightStream = false

  // 链路总体徽章状态
  const linkStatus = computed<'up' | 'degraded' | 'down'>(() => {
    if (error.value && !overview.value) return 'down'
    const h = overview.value?.health
    if (!h) return 'down'
    if (h.database === 'DOWN' || !h.mqtt?.connected) return 'down'
    if (
      h.status === 'DEGRADED' ||
      (h.mqtt?.queueDropped ?? 0) > 0 ||
      (h.kafkaProducer?.failed ?? 0) > 0 ||
      (h.kafkaConsumer?.droppedBatches ?? 0) > 0
    ) {
      return 'degraded'
    }
    return 'up'
  })

  const hasStale = computed(() => !!error.value && !!overview.value)

  async function loadOverview() {
    if (inFlightOverview) return
    inFlightOverview = true
    try {
      const data = await fetchOverview(windowMinutes.value)
      overview.value = data
      lastUpdated.value = data.timestamp || Date.now()
      error.value = null
    } catch (err) {
      error.value = extractError(err)
    } finally {
      inFlightOverview = false
      loading.value = false
    }
  }

  async function loadStream() {
    if (inFlightStream) return
    inFlightStream = true
    try {
      const list = await fetchEvents(selectedDevice.value ?? undefined, 30)
      // 首次加载不高亮整屏，只对后续轮询增量到达的事件做 1.6s 入场高亮
      const known = new Set(events.value.map((e) => e.eventId))
      const fresh = events.value.length === 0 ? [] : list.filter((e) => !known.has(e.eventId)).map((e) => e.eventId)
      events.value = list
      if (fresh.length) {
        const next = new Set(highlightedIds.value)
        fresh.forEach((id) => next.add(id))
        highlightedIds.value = next
        window.setTimeout(() => {
          const after = new Set(highlightedIds.value)
          fresh.forEach((id) => after.delete(id))
          highlightedIds.value = after
        }, 1600)
      }
      streamError.value = null
    } catch (err) {
      streamError.value = extractError(err)
    } finally {
      inFlightStream = false
    }
  }

  function restartTimers() {
    if (overviewTimer) window.clearInterval(overviewTimer)
    if (streamTimer) window.clearInterval(streamTimer)
    overviewTimer = null
    streamTimer = null
    if (!autoRefresh.value) return
    overviewTimer = window.setInterval(loadOverview, OVERVIEW_INTERVAL)
    streamTimer = window.setInterval(loadStream, STREAM_INTERVAL)
  }

  function toggleDevice(deviceId: string) {
    selectedDevice.value = selectedDevice.value === deviceId ? null : deviceId
  }

  function clearDevice() {
    selectedDevice.value = null
  }

  async function refreshAll() {
    await Promise.allSettled([loadOverview(), loadStream()])
  }

  async function submitInject(body: InjectEventRequest): Promise<{ ok: boolean; message: string }> {
    injecting.value = true
    try {
      await injectEvent(body)
      // 1.2 秒后刷新，等待消费落库
      window.setTimeout(() => void refreshAll(), 1200)
      window.setTimeout(() => void refreshAll(), 2600)
      return { ok: true, message: '已投递至 Kafka 管道（202）' }
    } catch (err) {
      return { ok: false, message: `投递失败：${extractError(err)}` }
    } finally {
      injecting.value = false
    }
  }

  watch(windowMinutes, () => {
    loading.value = true
    void loadOverview()
  })

  watch(selectedDevice, () => {
    highlightedIds.value = new Set()
    void loadStream()
  })

  watch(autoRefresh, restartTimers)

  onMounted(() => {
    void refreshAll()
    restartTimers()
    clockTimer = window.setInterval(() => {
      now.value = Date.now()
    }, 1000)
  })

  onBeforeUnmount(() => {
    if (overviewTimer) window.clearInterval(overviewTimer)
    if (streamTimer) window.clearInterval(streamTimer)
    if (clockTimer) window.clearInterval(clockTimer)
  })

  return {
    windowMinutes,
    autoRefresh,
    overview,
    loading,
    error,
    hasStale,
    lastUpdated,
    now,
    events,
    streamError,
    selectedDevice,
    highlightedIds,
    activeEvent,
    injecting,
    linkStatus,
    loadOverview,
    loadStream,
    refreshAll,
    toggleDevice,
    clearDevice,
    submitInject
  }
}
