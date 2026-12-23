<script setup lang="ts">
import type { EventItem } from '@/types'
import { formatInt, formatRelative, formatTime, formatTimeMs, payloadSummary, pickNumber } from '@/utils/format'

defineProps<{
  events: EventItem[]
  selectedDevice: string | null
  highlighted: Set<string>
  now: number
  error: string | null
}>()

const emit = defineEmits<{
  (e: 'select', item: EventItem): void
  (e: 'clear'): void
}>()

// 事件类型 → 标签配色
function typeClass(type: string): string {
  const t = (type || '').toLowerCase()
  if (t.includes('alarm') || t.includes('alert') || t.includes('error')) return 'rose'
  if (t.includes('warn')) return 'amber'
  if (t.includes('status') || t.includes('heartbeat')) return 'violet'
  return 'cyan'
}
</script>

<template>
  <section class="panel stream">
    <i class="corner tl" /><i class="corner tr" /><i class="corner bl" /><i class="corner br" />
    <header class="panel-head">
      <div class="panel-title">
        <i class="bar" />
        实时事件流
        <span class="en">LIVE STREAM</span>
      </div>
      <div class="panel-extra">
        <span v-if="selectedDevice" class="tag filter" @click="emit('clear')">
          设备 {{ selectedDevice }} <b>×</b>
        </span>
        <span class="live"><i class="led" />LIVE</span>
        <span class="num count">{{ formatInt(events.length) }} 条</span>
      </div>
    </header>

    <div v-if="error" class="stream-warn">事件流拉取失败：{{ error }}</div>

    <div class="panel-body body">
      <ul v-if="events.length" class="rows">
        <li
          v-for="e in events"
          :key="e.eventId"
          class="row"
          :class="{ fresh: highlighted.has(e.eventId) }"
          @click="emit('select', e)"
        >
          <span class="time num" :title="`${formatTimeMs(e.timestamp)} · ${formatRelative(e.timestamp, now)}`">{{ formatTime(e.timestamp) }}</span>
          <span class="dev num">{{ e.deviceId }}</span>
          <span class="type" :class="typeClass(e.eventType)">{{ e.eventType }}</span>
          <span class="vals num">
            <template v-if="pickNumber(e.payload, 'temperature') !== null">
              <span class="kv"><em>T</em>{{ pickNumber(e.payload, 'temperature')?.toFixed(1) }}℃</span>
            </template>
            <template v-if="pickNumber(e.payload, 'pressure') !== null">
              <span class="kv"><em>P</em>{{ pickNumber(e.payload, 'pressure')?.toFixed(1) }}kPa</span>
            </template>
            <template v-if="pickNumber(e.payload, 'humidity') !== null">
              <span class="kv"><em>H</em>{{ pickNumber(e.payload, 'humidity')?.toFixed(1) }}%</span>
            </template>
            <span
              v-if="
                pickNumber(e.payload, 'temperature') === null &&
                pickNumber(e.payload, 'pressure') === null &&
                pickNumber(e.payload, 'humidity') === null
              "
              class="raw"
            >
              {{ payloadSummary(e.payload) }}
            </span>
          </span>
        </li>
      </ul>
      <div v-else class="empty">
        <span>{{ selectedDevice ? `设备 ${selectedDevice} 暂无事件` : '等待新事件流入…' }}</span>
        <i class="dotline" />
      </div>
    </div>
  </section>
</template>

<style scoped>
.stream {
  flex: 1 1 auto;
  min-height: 280px;
}
.body {
  padding-top: 2px;
  overflow: hidden;
}
.live {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 10px;
  letter-spacing: 0.14em;
  color: var(--green);
}
.live .led {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--green);
  box-shadow: 0 0 8px var(--green);
  animation: blink 1.4s ease-in-out infinite;
}
@keyframes blink {
  0%,
  100% {
    opacity: 1;
  }
  50% {
    opacity: 0.25;
  }
}
.count {
  font-size: 11px;
  color: var(--text-faint);
}
.tag.filter {
  cursor: pointer;
  border-color: rgba(34, 211, 238, 0.5);
  background: rgba(34, 211, 238, 0.14);
  color: #dff9ff;
}
.tag.filter b {
  font-weight: 400;
  opacity: 0.8;
}

.stream-warn {
  margin: 0 14px 6px;
  padding: 5px 10px;
  border-radius: 6px;
  font-size: 11px;
  color: #f6d6a2;
  border: 1px solid rgba(251, 191, 36, 0.32);
  background: rgba(251, 191, 36, 0.08);
}

.rows {
  list-style: none;
  margin: 0;
  padding: 0;
  overflow-y: auto;
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.row {
  display: grid;
  grid-template-columns: 60px minmax(64px, 0.85fr) auto minmax(0, 1.5fr);
  align-items: center;
  gap: 8px;
  padding: 6px 8px;
  border-radius: 6px;
  border: 1px solid rgba(56, 189, 248, 0.06);
  background: rgba(10, 22, 40, 0.45);
  font-size: 11px;
  cursor: pointer;
  transition: background 0.25s ease, border-color 0.25s ease;
}
.row:hover {
  background: rgba(56, 189, 248, 0.08);
  border-color: rgba(56, 189, 248, 0.2);
}
/* 新事件入场高亮 */
.row.fresh {
  animation: fresh 1.6s ease-out;
}
@keyframes fresh {
  0% {
    background: rgba(34, 211, 238, 0.28);
    border-color: rgba(34, 211, 238, 0.6);
    transform: translateX(-6px);
    opacity: 0.4;
  }
  35% {
    opacity: 1;
    transform: none;
  }
  100% {
    background: transparent;
    border-color: transparent;
  }
}

.time {
  color: var(--text-faint);
  white-space: nowrap;
}
.dev {
  color: #dff1ff;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.type {
  padding: 1px 7px;
  border-radius: 999px;
  font-size: 10px;
  border: 1px solid;
  white-space: nowrap;
  justify-self: start;
}
.type.cyan {
  color: var(--cyan);
  border-color: rgba(34, 211, 238, 0.35);
  background: rgba(34, 211, 238, 0.08);
}
.type.violet {
  color: var(--violet);
  border-color: rgba(167, 139, 250, 0.35);
  background: rgba(167, 139, 250, 0.08);
}
.type.amber {
  color: var(--amber);
  border-color: rgba(251, 191, 36, 0.35);
  background: rgba(251, 191, 36, 0.08);
}
.type.rose {
  color: var(--rose);
  border-color: rgba(251, 113, 133, 0.38);
  background: rgba(251, 113, 133, 0.09);
}

.vals {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 10px;
  min-width: 0;
  overflow: hidden;
  color: #cfe3f8;
}
.kv {
  white-space: nowrap;
}
.kv em {
  font-style: normal;
  font-size: 9px;
  color: var(--text-faint);
  margin-right: 3px;
}
.raw {
  color: var(--text-faint);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.rel {
  text-align: right;
  color: var(--text-faint);
  white-space: nowrap;
}

@media (max-width: 720px) {
  .row {
    grid-template-columns: 62px minmax(0, 1fr) auto;
  }
  .vals {
    display: none;
  }
}
</style>
