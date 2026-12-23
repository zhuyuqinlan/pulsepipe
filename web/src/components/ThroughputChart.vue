<script setup lang="ts">
import { computed, ref } from 'vue'
import type { EChartsOption } from 'echarts'
import { useChart } from '@/composables/useChart'
import type { ThroughputPoint } from '@/types'
import { formatHourMinute, formatInt, formatTime } from '@/utils/format'

const props = defineProps<{
  data: ThroughputPoint[]
  windowMinutes: number
  loading: boolean
}>()

type Mode = 'both' | 'events' | 'devices'
const mode = ref<Mode>('both')
const el = ref<HTMLElement | null>(null)

const hasData = computed(() => props.data.length > 0)

// 桶间隔决定时间轴格式：短窗口用 HH:mm:ss
const useSeconds = computed(() => props.windowMinutes <= 30)

const xLabels = computed(() =>
  props.data.map((p) => (useSeconds.value ? formatTime(p.bucket) : formatHourMinute(p.bucket)))
)

const total = computed(() => props.data.reduce((s, p) => s + p.count, 0))
const peak = computed(() => props.data.reduce((m, p) => Math.max(m, p.count), 0))

const option = computed<EChartsOption>(() => {
  const d = props.data
  const showEvents = mode.value !== 'devices'
  const showDevices = mode.value !== 'events'

  return {
    animationDuration: 500,
    animationEasing: 'cubicOut',
    grid: { left: 8, right: 12, top: 34, bottom: 6, containLabel: true },
    legend: {
      top: 0,
      right: 0,
      itemWidth: 12,
      itemHeight: 8,
      itemGap: 16,
      icon: 'roundRect',
      textStyle: { color: '#8ea3c0', fontSize: 11 }
    },
    tooltip: {
      trigger: 'axis',
      backgroundColor: 'rgba(8, 16, 32, 0.92)',
      borderColor: 'rgba(56, 189, 248, 0.35)',
      borderWidth: 1,
      padding: [10, 12],
      textStyle: { color: '#e6f1ff', fontSize: 12 },
      axisPointer: {
        type: 'line',
        lineStyle: { color: 'rgba(56, 189, 248, 0.45)', width: 1, type: 'dashed' }
      },
      formatter: (params: unknown) => {
        const list = Array.isArray(params) ? params : [params]
        const first = list[0] as { dataIndex?: number } | undefined
        const idx = first?.dataIndex ?? 0
        const p = d[idx]
        if (!p) return ''
        return `
          <div style="min-width:150px">
            <div style="font-size:11px;color:#8ea3c0;margin-bottom:6px">${formatTime(p.bucket)}</div>
            <div style="display:flex;justify-content:space-between;gap:18px">
              <span><i style="display:inline-block;width:7px;height:7px;border-radius:50%;background:#22d3ee;margin-right:6px"></i>事件量</span>
              <b style="font-family:monospace">${formatInt(p.count)}</b>
            </div>
            <div style="display:flex;justify-content:space-between;gap:18px;margin-top:3px">
              <span><i style="display:inline-block;width:7px;height:7px;border-radius:50%;background:#a78bfa;margin-right:6px"></i>活跃设备</span>
              <b style="font-family:monospace">${formatInt(p.deviceCount)}</b>
            </div>
          </div>`
      }
    },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: xLabels.value,
      axisLine: { lineStyle: { color: 'rgba(56, 189, 248, 0.18)' } },
      axisTick: { show: false },
      axisLabel: {
        color: '#6f86a8',
        fontSize: 10,
        fontFamily: 'monospace',
        margin: 10,
        interval: Math.max(0, Math.ceil(props.data.length / 8) - 1),
        hideOverlap: false
      }
    },
    yAxis: [
      {
        type: 'value',
        splitNumber: 4,
        axisLabel: { color: '#5d7191', fontSize: 10, fontFamily: 'monospace' },
        splitLine: { lineStyle: { color: 'rgba(56, 189, 248, 0.08)', type: 'dashed' } }
      },
      {
        type: 'value',
        show: showDevices && showEvents,
        splitNumber: 4,
        axisLabel: { color: '#6b5ea8', fontSize: 10, fontFamily: 'monospace' },
        splitLine: { show: false }
      }
    ],
    series: [
      {
        name: '事件量',
        type: 'line',
        smooth: 0.35,
        showSymbol: false,
        symbolSize: 6,
        yAxisIndex: 0,
        data: showEvents ? d.map((p) => p.count) : [],
        lineStyle: { width: 2, color: '#22d3ee', shadowColor: 'rgba(34,211,238,0.45)', shadowBlur: 10 },
        itemStyle: { color: '#22d3ee', borderColor: '#06101f', borderWidth: 2 },
        areaStyle: {
          color: {
            type: 'linear',
            x: 0,
            y: 0,
            x2: 0,
            y2: 1,
            colorStops: [
              { offset: 0, color: 'rgba(34, 211, 238, 0.34)' },
              { offset: 0.75, color: 'rgba(34, 211, 238, 0.04)' },
              { offset: 1, color: 'rgba(34, 211, 238, 0)' }
            ]
          }
        },
        emphasis: { focus: 'series' }
      },
      {
        name: '活跃设备',
        type: 'line',
        smooth: 0.35,
        showSymbol: false,
        symbolSize: 6,
        yAxisIndex: showEvents ? 1 : 0,
        data: showDevices ? d.map((p) => p.deviceCount) : [],
        lineStyle: { width: 1.8, color: '#a78bfa', type: 'solid' },
        itemStyle: { color: '#a78bfa', borderColor: '#06101f', borderWidth: 2 },
        areaStyle: {
          color: {
            type: 'linear',
            x: 0,
            y: 0,
            x2: 0,
            y2: 1,
            colorStops: [
              { offset: 0, color: 'rgba(167, 139, 250, 0.22)' },
              { offset: 1, color: 'rgba(167, 139, 250, 0)' }
            ]
          }
        },
        emphasis: { focus: 'series' }
      }
    ]
  }
})

useChart(el, option)
</script>

<template>
  <section class="panel chart-panel">
    <i class="corner tl" /><i class="corner tr" /><i class="corner bl" /><i class="corner br" />
    <header class="panel-head">
      <div class="panel-title">
        <i class="bar" />
        实时吞吐趋势
        <span class="en">THROUGHPUT TREND</span>
      </div>
      <div class="panel-extra">
        <span class="stat num">窗口合计 <b>{{ formatInt(total) }}</b></span>
        <span class="stat num">峰值 <b>{{ formatInt(peak) }}</b></span>
        <div class="seg" role="group" aria-label="指标切换">
          <button type="button" :class="{ on: mode === 'both' }" @click="mode = 'both'">双指标</button>
          <button type="button" :class="{ on: mode === 'events' }" @click="mode = 'events'">事件量</button>
          <button type="button" :class="{ on: mode === 'devices' }" @click="mode = 'devices'">活跃设备</button>
        </div>
      </div>
    </header>

    <div class="panel-body chart-body">
      <div v-show="hasData" ref="el" class="chart" />
      <div v-if="!hasData" class="empty">
        <svg viewBox="0 0 120 36" class="empty-art" aria-hidden="true">
          <path d="M2 28h116" stroke="rgba(56,189,248,0.25)" stroke-dasharray="3 4" fill="none" />
          <path d="M2 28 L30 28 L38 20 L48 28 L96 28 L104 22 L118 28" fill="none" stroke="rgba(56,189,248,0.4)" stroke-width="1.2" />
        </svg>
        <span>{{ loading ? '正在读取链路数据…' : '当前窗口暂无事件流入' }}</span>
        <i class="dotline" />
      </div>
    </div>
  </section>
</template>

<style scoped>
.chart-panel {
  flex: 1 1 auto;
  min-height: 220px;
}
.chart-body {
  position: relative;
}
.chart {
  position: absolute;
  inset: 0 14px 12px;
}
.stat {
  font-size: 11px;
  color: var(--text-faint);
  white-space: nowrap;
}
.stat b {
  color: #d7ebff;
  font-weight: 600;
}
.empty-art {
  width: 120px;
  height: 36px;
}
@media (max-width: 720px) {
  .panel-extra .stat {
    display: none;
  }
}
</style>
