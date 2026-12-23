<script setup lang="ts">
import { computed, ref } from 'vue'
import type { EChartsOption } from 'echarts'
import { useChart } from '@/composables/useChart'
import type { DashboardStats, EventTypeStat } from '@/types'
import { formatInt, formatNum } from '@/utils/format'

const props = defineProps<{
  stats: DashboardStats | null
  eventTypes: EventTypeStat[]
}>()

const gaugeEl = ref<HTMLElement | null>(null)
const donutEl = ref<HTMLElement | null>(null)

const PALETTE = ['#22d3ee', '#a78bfa', '#34d399', '#fbbf24', '#fb7185', '#38bdf8', '#94a3b8']

// 温度量程 0-50，压力量程 80-120
const tempRatio = computed(() => {
  const v = props.stats?.avgTemperature
  if (v == null) return null
  return Math.min(1, Math.max(0, v / 50))
})
const pressRatio = computed(() => {
  const v = props.stats?.avgPressure
  if (v == null) return null
  return Math.min(1, Math.max(0, (v - 80) / 40))
})

const gaugeOption = computed<EChartsOption>(() => {
  const make = (ratio: number | null, min: number, max: number, color: string) => ({
    type: 'gauge' as const,
    startAngle: 210,
    endAngle: -30,
    min,
    max,
    radius: '78%',
    center: ['50%', '62%'],
    progress: { show: true, width: 7, roundCap: true, itemStyle: { color } },
    axisLine: { roundCap: true, lineStyle: { width: 7, color: [[1, 'rgba(56,189,248,0.14)']] } },
    pointer: { show: false },
    anchor: { show: false },
    axisTick: { show: false },
    splitLine: { show: false },
    axisLabel: { show: false },
    title: { show: false },
    detail: { show: false },
    data: [{ value: ratio == null ? min : min + ratio * (max - min) }]
  })

  return {
    animationDuration: 600,
    series: [
      { ...make(tempRatio.value, 0, 50, '#fbbf24'), center: ['27%', '62%'] },
      { ...make(pressRatio.value, 80, 120, '#a78bfa'), center: ['73%', '62%'] }
    ]
  }
})

const totalTypes = computed(() => props.eventTypes.reduce((s, t) => s + t.count, 0))

const donutOption = computed<EChartsOption>(() => ({
  animationDuration: 600,
  tooltip: {
    trigger: 'item',
    backgroundColor: 'rgba(8,16,32,0.92)',
    borderColor: 'rgba(56,189,248,0.35)',
    borderWidth: 1,
    textStyle: { color: '#e6f1ff', fontSize: 12 },
    formatter: '{b}<br/>{c} 条 · {d}%'
  },
  series: [
    {
      type: 'pie',
      radius: ['58%', '82%'],
      center: ['50%', '50%'],
      avoidLabelOverlap: true,
      itemStyle: { borderColor: '#0a1322', borderWidth: 2 },
      label: { show: false },
      labelLine: { show: false },
      data: props.eventTypes.map((t, i) => ({
        name: t.eventType || 'unknown',
        value: t.count,
        itemStyle: { color: PALETTE[i % PALETTE.length] }
      }))
    }
  ]
}))

useChart(gaugeEl, gaugeOption)
useChart(donutEl, donutOption)
</script>

<template>
  <section class="panel gauges">
    <i class="corner tl" /><i class="corner tr" /><i class="corner bl" /><i class="corner br" />
    <header class="panel-head">
      <div class="panel-title">
        <i class="bar" />
        温压态势与事件分布
        <span class="en">TELEMETRY GAUGES</span>
      </div>
      <div class="panel-extra">
        <span class="num sum-text">类型合计 <b>{{ formatInt(totalTypes) }}</b></span>
      </div>
    </header>

    <div class="panel-body wrap">
      <div class="half">
        <div class="gauge-box">
          <div ref="gaugeEl" class="gauge" />
          <div class="gauge-read">
            <div class="read temp">
              <div><span class="num v">{{ tempRatio == null ? '--' : formatNum(stats?.avgTemperature, 1) }}</span> <span class="u">℃</span></div>
              <span class="l">平均温度</span>
            </div>
            <div class="read press">
              <div><span class="num v">{{ pressRatio == null ? '--' : formatNum(stats?.avgPressure, 1) }}</span> <span class="u">kPa</span></div>
              <span class="l">平均压力</span>
            </div>
          </div>
        </div>
      </div>

      <div class="half">
        <div v-if="eventTypes.length" class="donut-box">
          <div ref="donutEl" class="donut" />
          <ul class="legend">
            <li v-for="(t, i) in eventTypes" :key="t.eventType">
              <i class="sw" :style="{ background: PALETTE[i % PALETTE.length] }" />
              <span class="n">{{ t.eventType || 'unknown' }}</span>
              <span class="num c">{{ formatInt(t.count) }}</span>
              <span class="num p">{{ totalTypes ? ((t.count / totalTypes) * 100).toFixed(0) : 0 }}%</span>
            </li>
          </ul>
        </div>
        <div v-else class="empty">
          <span>窗口内暂无事件类型统计</span>
          <i class="dotline" />
        </div>
      </div>
    </div>
  </section>
</template>

<style scoped>
.gauges {
  flex: none;
}
.sum-text {
  white-space: nowrap;
}
.sum-text b {
  color: #d7ebff;
  font-weight: 600;
}
.wrap {
  flex-direction: row;
  gap: 12px;
  align-items: stretch;
}
.half {
  flex: 1 1 0;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.gauge-box {
  position: relative;
  flex: 1;
  min-height: 108px;
  border-radius: 8px;
  border: 1px solid rgba(56, 189, 248, 0.12);
  background: rgba(8, 16, 32, 0.4);
}
.gauge {
  position: absolute;
  inset: 0;
}
.gauge-read {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 8px;
  display: flex;
  justify-content: space-around;
  background: linear-gradient(180deg, transparent, rgba(8, 16, 32, 0.85) 45%);
  padding-top: 8px;
  pointer-events: none;
}
.read {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 1px;
  width: 48%;
}
.read .v {
  font-size: 19px;
  font-weight: 600;
  color: #f2f9ff;
}
.read .u {
  font-size: 10px;
  color: var(--text-dim);
}
.read .l {
  font-size: 10px;
  color: var(--text-faint);
}
.read.temp .v {
  color: #ffd77a;
}
.read.press .v {
  color: #cdbcff;
}

.donut-box {
  display: flex;
  align-items: center;
  gap: 10px;
  flex: 1;
  min-height: 108px;
  border-radius: 8px;
  border: 1px solid rgba(56, 189, 248, 0.12);
  background: rgba(8, 16, 32, 0.4);
  padding: 8px 10px;
}
.donut {
  flex: none;
  width: 84px;
  height: 84px;
}
.legend {
  list-style: none;
  margin: 0;
  padding: 0;
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 5px;
  max-height: 116px;
  overflow-y: auto;
}
.legend li {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 11px;
}
.legend .sw {
  width: 7px;
  height: 7px;
  border-radius: 2px;
  flex: none;
}
.legend .n {
  flex: 1;
  min-width: 0;
  color: #cfe3f8;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.legend .c {
  color: #eaf5ff;
}
.legend .p {
  width: 32px;
  text-align: right;
  color: var(--text-faint);
}

@media (max-width: 720px) {
  .wrap {
    flex-direction: column;
  }
}
</style>
