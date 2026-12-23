<script setup lang="ts">
import { computed } from 'vue'
import type { DeviceRankItem } from '@/types'
import { formatInt, formatNum, formatRelative } from '@/utils/format'

const props = defineProps<{
  items: DeviceRankItem[]
  selected: string | null
  now: number
}>()

const emit = defineEmits<{ (e: 'toggle', deviceId: string): void; (e: 'clear'): void }>()

const maxCount = computed(() => props.items.reduce((m, d) => Math.max(m, d.count), 0) || 1)
</script>

<template>
  <section class="panel rank">
    <i class="corner tl" /><i class="corner tr" /><i class="corner bl" /><i class="corner br" />
    <header class="panel-head">
      <div class="panel-title">
        <i class="bar" />
        设备活跃度排行
        <span class="en">TOP DEVICES</span>
      </div>
      <div class="panel-extra">
        <span v-if="selected" class="tag filter" @click="emit('clear')">
          已筛选 {{ selected }} <b>×</b>
        </span>
        <span v-else class="hint">点击设备筛选事件流</span>
      </div>
    </header>

    <div class="panel-body list">
      <template v-if="items.length">
        <button
          v-for="(d, i) in items"
          :key="d.deviceId"
          type="button"
          class="row"
          :class="{ on: selected === d.deviceId }"
          @click="emit('toggle', d.deviceId)"
        >
          <span class="idx num" :class="{ top: i < 3 }">{{ String(i + 1).padStart(2, '0') }}</span>
          <span class="main">
            <span class="line1">
              <span class="id num">{{ d.deviceId }}</span>
              <span class="count num">{{ formatInt(d.count) }} <em>条</em></span>
            </span>
            <span class="track">
              <i class="fill" :style="{ width: `${Math.max(2, (d.count / maxCount) * 100)}%` }" />
            </span>
            <span class="line2">
              <span class="num">均温 {{ d.avgTemperature == null ? '--' : formatNum(d.avgTemperature, 1) }}℃</span>
              <span class="num">{{ formatRelative(d.lastSeen, now) }}</span>
            </span>
          </span>
        </button>
      </template>
      <div v-else class="empty">
        <span>窗口内暂无设备上报</span>
        <i class="dotline" />
      </div>
    </div>
  </section>
</template>

<style scoped>
.rank {
  flex: 1 1 auto;
  min-height: 180px;
}
.list {
  gap: 3px;
  overflow-y: auto;
  max-height: 100%;
}
.hint {
  font-size: 11px;
  color: var(--text-faint);
  white-space: nowrap;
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

.row {
  appearance: none;
  width: 100%;
  flex: none;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 5px 9px;
  border-radius: 7px;
  border: 1px solid transparent;
  background: transparent;
  color: inherit;
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  transition: background 0.16s ease, border-color 0.16s ease;
}
.row:hover {
  background: rgba(56, 189, 248, 0.07);
  border-color: rgba(56, 189, 248, 0.18);
}
.row.on {
  background: rgba(34, 211, 238, 0.12);
  border-color: rgba(34, 211, 238, 0.45);
}

.idx {
  flex: none;
  width: 22px;
  font-size: 12px;
  color: var(--text-faint);
  text-align: center;
}
.idx.top {
  color: var(--cyan);
}

.main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.line1 {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
}
.id {
  font-size: 12px;
  color: #e3f0ff;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.count {
  font-size: 13px;
  font-weight: 600;
  color: #f0f8ff;
  white-space: nowrap;
}
.count em {
  font-style: normal;
  font-size: 10px;
  font-weight: 400;
  color: var(--text-faint);
}

.track {
  position: relative;
  height: 4px;
  border-radius: 2px;
  background: rgba(56, 189, 248, 0.1);
  overflow: hidden;
}
.fill {
  position: absolute;
  inset: 0 auto 0 0;
  border-radius: 2px;
  background: linear-gradient(90deg, rgba(34, 211, 238, 0.35), var(--cyan));
  transition: width 0.5s cubic-bezier(0.22, 1, 0.36, 1);
}
.row.on .fill {
  background: linear-gradient(90deg, rgba(52, 211, 153, 0.4), var(--green));
}

.line2 {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  font-size: 10px;
  color: var(--text-faint);
}
</style>
