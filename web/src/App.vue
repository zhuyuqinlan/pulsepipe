<script setup lang="ts">
import { computed, ref } from 'vue'
import { useDashboard } from '@/composables/useDashboard'
import TopBar from '@/components/TopBar.vue'
import ErrorBanner from '@/components/ErrorBanner.vue'
import KpiRow from '@/components/KpiRow.vue'
import ThroughputChart from '@/components/ThroughputChart.vue'
import PipelineTopology from '@/components/PipelineTopology.vue'
import DeviceRank from '@/components/DeviceRank.vue'
import LiveStream from '@/components/LiveStream.vue'
import GaugePanel from '@/components/GaugePanel.vue'
import EventDrawer from '@/components/EventDrawer.vue'
import InjectModal from '@/components/InjectModal.vue'
import type { InjectEventRequest } from '@/types'

const {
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
  refreshAll,
  toggleDevice,
  clearDevice,
  submitInject
} = useDashboard()

const injectOpen = ref(false)
const refreshing = ref(false)
const toast = ref<{ type: 'ok' | 'err'; text: string } | null>(null)
let toastTimer: number | null = null

function showToast(type: 'ok' | 'err', text: string) {
  toast.value = { type, text }
  if (toastTimer) window.clearTimeout(toastTimer)
  toastTimer = window.setTimeout(() => (toast.value = null), 3200)
}

async function handleRefresh() {
  refreshing.value = true
  await refreshAll()
  refreshing.value = false
}

async function handleInject(body: InjectEventRequest) {
  const res = await submitInject(body)
  showToast(res.ok ? 'ok' : 'err', res.message)
  if (res.ok) injectOpen.value = false
}

const throughput = computed(() => overview.value?.throughput ?? [])
const topDevices = computed(() => overview.value?.topDevices ?? [])
const eventTypes = computed(() => overview.value?.eventTypes ?? [])
</script>

<template>
  <div class="screen">
    <TopBar
      :window-minutes="windowMinutes"
      :auto-refresh="autoRefresh"
      :now="now"
      :link-status="linkStatus"
      :last-updated="lastUpdated"
      :refreshing="refreshing"
      @update:window-minutes="(v) => (windowMinutes = v)"
      @update:auto-refresh="(v) => (autoRefresh = v)"
      @refresh="handleRefresh"
      @open-inject="injectOpen = true"
    />

    <ErrorBanner v-if="error" :message="error" :stale="hasStale" :last-updated="lastUpdated" @retry="handleRefresh" />

    <KpiRow :stats="overview?.stats ?? null" :throughput="throughput" :window-minutes="windowMinutes" :loading="loading" />

    <div class="main-grid">
      <!-- 左列：设备排行 + 温压态势 -->
      <div class="col left">
        <DeviceRank :items="topDevices" :selected="selectedDevice" :now="now" @toggle="toggleDevice" @clear="clearDevice" />
        <GaugePanel :stats="overview?.stats ?? null" :event-types="eventTypes" />
      </div>

      <!-- 中列：吞吐主图 + 拓扑 -->
      <div class="col mid">
        <ThroughputChart :data="throughput" :window-minutes="windowMinutes" :loading="loading" />
        <PipelineTopology :health="overview?.health ?? null" :stats="overview?.stats ?? null" />
      </div>

      <!-- 右列：实时事件流 -->
      <div class="col right">
        <LiveStream
          :events="events"
          :selected-device="selectedDevice"
          :highlighted="highlightedIds"
          :now="now"
          :error="streamError"
          @select="(e) => (activeEvent = e)"
          @clear="clearDevice"
        />
      </div>
    </div>

    <EventDrawer :event="activeEvent" @close="activeEvent = null" />
    <InjectModal :open="injectOpen" :submitting="injecting" @close="injectOpen = false" @submit="handleInject" />

    <Transition name="toast">
      <div v-if="toast" class="toast" :class="toast.type" role="status">
        <i class="led" />
        {{ toast.text }}
      </div>
    </Transition>
  </div>
</template>

<style scoped>
.col.mid .panel:first-child {
  flex: 1 1 auto;
}

.toast {
  position: fixed;
  left: 50%;
  bottom: 26px;
  transform: translateX(-50%);
  z-index: 90;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 9px 16px;
  border-radius: 999px;
  font-size: 13px;
  border: 1px solid;
  backdrop-filter: blur(10px);
  box-shadow: 0 18px 40px -20px rgba(0, 0, 0, 0.9);
}
.toast .led {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: currentColor;
  box-shadow: 0 0 8px currentColor;
}
.toast.ok {
  color: var(--green);
  border-color: rgba(52, 211, 153, 0.45);
  background: rgba(10, 32, 28, 0.88);
}
.toast.err {
  color: var(--rose);
  border-color: rgba(251, 113, 133, 0.45);
  background: rgba(36, 14, 22, 0.9);
}

.toast-enter-active,
.toast-leave-active {
  transition: opacity 0.22s ease, transform 0.22s ease;
}
.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translate(-50%, 10px);
}
</style>
