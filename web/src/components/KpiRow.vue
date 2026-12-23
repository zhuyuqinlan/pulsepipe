<script setup lang="ts">
import { computed } from 'vue'
import type { DashboardStats, ThroughputPoint } from '@/types'
import { formatCompact, formatInt, formatNum } from '@/utils/format'

const props = defineProps<{
  stats: DashboardStats | null
  throughput: ThroughputPoint[]
  windowMinutes: number
  loading: boolean
}>()

// 由吞吐数据生成迷你折线路径
function sparkPath(values: number[], w = 96, h = 26): string {
  if (!values.length) return ''
  const max = Math.max(...values, 1)
  const min = Math.min(...values)
  const span = max - min || 1
  const step = values.length > 1 ? w / (values.length - 1) : w
  return values
    .map((v, i) => {
      const x = +(i * step).toFixed(1)
      const y = +(h - 2 - ((v - min) / span) * (h - 4)).toFixed(1)
      return `${i === 0 ? 'M' : 'L'}${x},${y}`
    })
    .join(' ')
}

const counts = computed(() => props.throughput.map((p) => p.count))
const spark = computed(() => sparkPath(counts.value))
const sparkArea = computed(() => (spark.value ? `${spark.value} L96,26 L0,26 Z` : ''))
const sparkLast = computed(() => (counts.value.length ? counts.value[counts.value.length - 1] : 0))
const sparkMax = computed(() => (counts.value.length ? Math.max(...counts.value) : 0))

interface Card {
  key: string
  label: string
  en: string
  value: string
  unit: string
  sub: string
  accent: string
  icon: string
}

const cards = computed<Card[]>(() => {
  const s = props.stats
  const total = s?.totalEvents ?? 0
  const eps = s?.eventsPerSecond ?? 0
  return [
    {
      key: 'total',
      label: '窗口内事件总量',
      en: 'WINDOW EVENTS',
      value: formatInt(total),
      unit: '条',
      sub: `统计窗口 ${props.windowMinutes} 分钟`,
      accent: 'cyan',
      icon: 'M3 12h4l2.5-6 4 12 3-8 2 4h3.5'
    },
    {
      key: 'devices',
      label: '活跃设备数',
      en: 'ACTIVE DEVICES',
      value: formatInt(s?.activeDevices ?? 0),
      unit: '台',
      sub: props.stats && total > 0 ? `设备均产 ${formatNum(total / Math.max(1, props.stats.activeDevices), 1)} 条` : '窗口内上报过事件',
      accent: 'ice',
      icon: 'M4 18v-5m5 5V7m5 11v-8m5 8V5'
    },
    {
      key: 'eps',
      label: '实时吞吐速率',
      en: 'THROUGHPUT',
      value: formatNum(eps, 1),
      unit: '条/秒',
      sub: `峰值 ${formatInt(sparkMax.value)} / 桶`,
      accent: 'green',
      icon: 'M4 17l5-6 4 4 7-9'
    },
    {
      key: 'temp',
      label: '平均温度',
      en: 'AVG TEMPERATURE',
      value: formatNum(s?.avgTemperature ?? null, 1),
      unit: '℃',
      sub: s?.avgTemperature == null ? '窗口内无温度样本' : '量程 0 – 50 ℃',
      accent: 'amber',
      icon: 'M12 4v10m0 0a3 3 0 1 0 0 6 3 3 0 0 0 0-6Zm-2.5-6h5'
    },
    {
      key: 'press',
      label: '平均压力',
      en: 'AVG PRESSURE',
      value: formatNum(s?.avgPressure ?? null, 1),
      unit: 'kPa',
      sub: s?.avgPressure == null ? '窗口内无压力样本' : '量程 80 – 120 kPa',
      accent: 'violet',
      icon: 'M12 20a8 8 0 1 0 0-16 8 8 0 0 0 0 16Zm0-8 4-4'
    },
    {
      key: 'all',
      label: '累计落库事件',
      en: 'ALL-TIME STORED',
      value: formatCompact(s?.allTimeEvents ?? 0),
      unit: '条',
      sub: `精确值 ${formatInt(s?.allTimeEvents ?? 0)}`,
      accent: 'cyan',
      icon: 'M4 7c0-1.7 3.6-3 8-3s8 1.3 8 3-3.6 3-8 3-8-1.3-8-3Zm0 0v10c0 1.7 3.6 3 8 3s8-1.3 8-3V7M4 12c0 1.7 3.6 3 8 3s8-1.3 8-3'
    }
  ]
})
</script>

<template>
  <section class="kpi-row">
    <article v-for="c in cards" :key="c.key" class="panel kpi" :class="[`a-${c.accent}`, { loading }]">
      <i class="corner tl" /><i class="corner tr" /><i class="corner bl" /><i class="corner br" />
      <div class="top">
        <div class="label">
          <span class="cn">{{ c.label }}</span>
          <span class="en num">{{ c.en }}</span>
        </div>
        <svg class="ico" viewBox="0 0 24 24" aria-hidden="true">
          <path :d="c.icon" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" />
        </svg>
      </div>

      <div class="value">
        <span class="num v">{{ c.value }}</span>
        <span class="unit">{{ c.unit }}</span>
      </div>

      <div class="foot">
        <span class="sub">{{ c.sub }}</span>
        <!-- 迷你趋势：仅事件总量与吞吐卡使用真实 sparkline -->
        <svg v-if="(c.key === 'total' || c.key === 'eps') && spark" class="spark" viewBox="0 0 96 26" preserveAspectRatio="none">
          <defs>
            <linearGradient :id="`sg-${c.key}`" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stop-color="currentColor" stop-opacity="0.35" />
              <stop offset="100%" stop-color="currentColor" stop-opacity="0" />
            </linearGradient>
          </defs>
          <path :d="sparkArea" :fill="`url(#sg-${c.key})`" />
          <path :d="spark" fill="none" stroke="currentColor" stroke-width="1.4" stroke-linejoin="round" />
        </svg>
        <span v-else-if="c.key === 'eps'" class="spark-empty num">--</span>
        <span v-else-if="c.key === 'temp' || c.key === 'press'" class="range">
          <i
            class="fill"
            :style="{
              width: `${
                c.key === 'temp'
                  ? Math.min(100, Math.max(0, ((stats?.avgTemperature ?? 0) / 50) * 100))
                  : Math.min(100, Math.max(0, (((stats?.avgPressure ?? 80) - 80) / 40) * 100))
              }%`
            }"
          />
        </span>
        <span v-else-if="c.key === 'devices'" class="range">
          <i class="fill" :style="{ width: `${Math.min(100, (stats?.activeDevices ?? 0) * 6)}%` }" />
        </span>
        <span v-else class="range">
          <i class="fill" :style="{ width: `${Math.min(100, (sparkLast / Math.max(1, sparkMax)) * 100)}%` }" />
        </span>
      </div>
    </article>
  </section>
</template>

<style scoped>
.kpi {
  padding: 12px 14px 11px;
  gap: 6px;
  overflow: hidden;
  transition: border-color 0.2s ease, transform 0.2s ease;
}
.kpi:hover {
  border-color: var(--panel-line-strong);
  transform: translateY(-1px);
}
.kpi.loading {
  opacity: 0.75;
}

.top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 8px;
}

.label {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}
.label .cn {
  font-size: 12px;
  color: #c5d8f0;
  letter-spacing: 0.04em;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.label .en {
  font-size: 9px;
  letter-spacing: 0.18em;
  color: var(--text-faint);
}

.ico {
  width: 20px;
  height: 20px;
  flex: none;
  color: var(--accent);
  opacity: 0.9;
}

.value {
  display: flex;
  align-items: baseline;
  gap: 6px;
  margin-top: 2px;
}
.value .v {
  font-size: 30px;
  font-weight: 600;
  line-height: 1.05;
  color: #f2f9ff;
  text-shadow: 0 0 22px color-mix(in srgb, var(--accent) 32%, transparent);
}
.value .unit {
  font-size: 12px;
  color: var(--text-dim);
}

.foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: auto;
  padding-top: 4px;
}
.sub {
  font-size: 11px;
  color: var(--text-faint);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  min-width: 0;
}

.spark {
  width: 96px;
  height: 26px;
  flex: none;
  color: var(--accent);
}
.spark-empty {
  font-size: 11px;
  color: var(--text-faint);
}

.range {
  position: relative;
  flex: none;
  width: 84px;
  height: 4px;
  border-radius: 2px;
  background: rgba(56, 189, 248, 0.12);
  overflow: hidden;
}
.range .fill {
  position: absolute;
  inset: 0 auto 0 0;
  border-radius: 2px;
  background: linear-gradient(90deg, color-mix(in srgb, var(--accent) 40%, transparent), var(--accent));
  transition: width 0.5s cubic-bezier(0.22, 1, 0.36, 1);
}

.a-cyan {
  --accent: var(--cyan);
}
.a-ice {
  --accent: var(--ice);
}
.a-green {
  --accent: var(--green);
}
.a-amber {
  --accent: var(--amber);
}
.a-violet {
  --accent: var(--violet);
}

@media (max-width: 1560px) {
  .value .v {
    font-size: 26px;
  }
}
</style>
