<script setup lang="ts">
import { computed } from 'vue'
import { WINDOW_OPTIONS } from '@/composables/useDashboard'
import { formatDate, formatTime } from '@/utils/format'

const props = defineProps<{
  windowMinutes: number
  autoRefresh: boolean
  now: number
  linkStatus: 'up' | 'degraded' | 'down'
  lastUpdated: number
  refreshing: boolean
}>()

const emit = defineEmits<{
  (e: 'update:windowMinutes', v: number): void
  (e: 'update:autoRefresh', v: boolean): void
  (e: 'refresh'): void
  (e: 'openInject'): void
}>()

const badge = computed(() => {
  if (props.linkStatus === 'up') return { cls: 'up', text: 'UP 运行正常' }
  if (props.linkStatus === 'degraded') return { cls: 'degraded', text: 'DEGRADED 链路降级' }
  return { cls: 'down', text: '连接中断 接口不可达' }
})
</script>

<template>
  <header class="topbar">
    <!-- 左侧：Logo 与标题 -->
    <div class="brand">
      <svg class="logo" viewBox="0 0 44 44" aria-hidden="true">
        <defs>
          <linearGradient id="lg" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stop-color="#22d3ee" />
            <stop offset="100%" stop-color="#38bdf8" />
          </linearGradient>
        </defs>
        <rect x="1.5" y="1.5" width="41" height="41" rx="11" fill="rgba(34,211,238,0.06)" stroke="url(#lg)" stroke-opacity="0.55" />
        <path d="M8 23h5l3-8 4.5 15 4-20 4 13 2.5-6H36" fill="none" stroke="url(#lg)" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" />
        <circle cx="36" cy="17" r="2.2" fill="#34d399" class="pulse-dot" />
      </svg>
      <div class="titles">
        <h1>PulsePipe 实时事件中枢</h1>
        <p class="num">REAL-TIME EVENT PIPELINE TELEMETRY</p>
      </div>
    </div>

    <!-- 中间：链路状态徽章 -->
    <div class="center">
      <span class="badge" :class="badge.cls">
        <i class="led" />
        {{ badge.text }}
      </span>
      <span class="meta num">
        数据时间 {{ lastUpdated ? formatTime(lastUpdated) : '--:--:--' }}
      </span>
    </div>

    <!-- 右侧：窗口选择 / 自动刷新 / 时钟 -->
    <div class="right">
      <div class="seg" role="group" aria-label="时间窗口">
        <button
          v-for="opt in WINDOW_OPTIONS"
          :key="opt.value"
          type="button"
          :class="{ on: windowMinutes === opt.value }"
          @click="emit('update:windowMinutes', opt.value)"
        >
          {{ opt.label }}
        </button>
      </div>

      <button
        type="button"
        class="switch"
        :class="{ on: autoRefresh }"
        role="switch"
        :aria-checked="autoRefresh"
        @click="emit('update:autoRefresh', !autoRefresh)"
      >
        <span class="track"><i class="knob" /></span>
        <span class="label">自动刷新</span>
      </button>

      <button type="button" class="btn" :disabled="refreshing" @click="emit('refresh')">
        {{ refreshing ? '刷新中…' : '立即刷新' }}
      </button>

      <button type="button" class="btn primary" @click="emit('openInject')">注入测试事件</button>

      <div class="clock">
        <div class="time num">{{ formatTime(now) }}</div>
        <div class="date num">{{ formatDate(now) }}</div>
      </div>
    </div>
  </header>
</template>

<style scoped>
.topbar {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
  padding: 10px 16px;
  border: 1px solid var(--panel-line);
  border-radius: var(--radius);
  background: linear-gradient(180deg, rgba(18, 34, 62, 0.78), rgba(9, 18, 34, 0.62));
  backdrop-filter: blur(14px);
  -webkit-backdrop-filter: blur(14px);
  flex: none;
}

.topbar::after {
  content: '';
  position: absolute;
  left: 10%;
  right: 10%;
  bottom: -1px;
  height: 1px;
  background: linear-gradient(90deg, transparent, rgba(34, 211, 238, 0.7), transparent);
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
}

.logo {
  width: 40px;
  height: 40px;
  flex: none;
}

.pulse-dot {
  animation: blink 2s ease-in-out infinite;
}

@keyframes blink {
  0%,
  100% {
    opacity: 1;
  }
  50% {
    opacity: 0.3;
  }
}

.titles h1 {
  margin: 0;
  font-size: 20px;
  font-weight: 700;
  letter-spacing: 0.04em;
  background: linear-gradient(90deg, #ffffff 0%, #bfe9ff 55%, #7dd3fc 100%);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
  white-space: nowrap;
}

.titles p {
  margin: 3px 0 0;
  font-size: 10px;
  letter-spacing: 0.24em;
  color: var(--text-faint);
  white-space: nowrap;
}

.center {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.badge {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 5px 12px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.04em;
  border: 1px solid;
  white-space: nowrap;
}
.badge .led {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: currentColor;
  box-shadow: 0 0 8px currentColor;
  animation: blink 1.6s ease-in-out infinite;
}
.badge.up {
  color: var(--green);
  border-color: rgba(52, 211, 153, 0.4);
  background: rgba(52, 211, 153, 0.08);
}
.badge.degraded {
  color: var(--amber);
  border-color: rgba(251, 191, 36, 0.42);
  background: rgba(251, 191, 36, 0.09);
}
.badge.down {
  color: var(--rose);
  border-color: rgba(251, 113, 133, 0.45);
  background: rgba(251, 113, 133, 0.1);
}

.meta {
  font-size: 11px;
  color: var(--text-faint);
}

.right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.switch {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  appearance: none;
  border: 0;
  background: transparent;
  color: var(--text-dim);
  font-family: inherit;
  font-size: 12px;
  cursor: pointer;
  padding: 4px 2px;
}
.switch .track {
  position: relative;
  width: 32px;
  height: 17px;
  border-radius: 999px;
  border: 1px solid rgba(56, 189, 248, 0.28);
  background: rgba(8, 16, 32, 0.7);
  transition: background 0.2s ease, border-color 0.2s ease;
}
.switch .knob {
  position: absolute;
  top: 2px;
  left: 2px;
  width: 11px;
  height: 11px;
  border-radius: 50%;
  background: #6b84a6;
  transition: transform 0.2s ease, background 0.2s ease;
}
.switch.on {
  color: #d7efff;
}
.switch.on .track {
  background: rgba(34, 211, 238, 0.22);
  border-color: rgba(34, 211, 238, 0.55);
}
.switch.on .knob {
  transform: translateX(15px);
  background: var(--cyan);
  box-shadow: 0 0 8px rgba(34, 211, 238, 0.7);
}

.clock {
  text-align: right;
  padding-left: 12px;
  border-left: 1px solid rgba(56, 189, 248, 0.16);
}
.clock .time {
  font-size: 19px;
  font-weight: 600;
  color: #eaf6ff;
  line-height: 1.1;
}
.clock .date {
  font-size: 10px;
  color: var(--text-faint);
  letter-spacing: 0.1em;
}

@media (max-width: 900px) {
  .titles h1 {
    font-size: 17px;
  }
  .clock {
    border-left: 0;
    padding-left: 0;
  }
}
</style>
