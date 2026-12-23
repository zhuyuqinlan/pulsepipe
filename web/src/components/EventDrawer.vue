<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import type { EventItem } from '@/types'
import { formatTimeMs, highlightJson } from '@/utils/format'

const props = defineProps<{ event: EventItem | null }>()
const emit = defineEmits<{ (e: 'close'): void }>()

const copied = ref(false)
const copyError = ref('')

const jsonHtml = computed(() => (props.event ? highlightJson(props.event) : ''))

watch(
  () => props.event,
  () => {
    copied.value = false
    copyError.value = ''
  }
)

async function copyId() {
  if (!props.event) return
  const text = props.event.eventId
  try {
    if (navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(text)
    } else {
      // 降级：临时 textarea
      const ta = document.createElement('textarea')
      ta.value = text
      ta.style.position = 'fixed'
      ta.style.opacity = '0'
      document.body.appendChild(ta)
      ta.select()
      document.execCommand('copy')
      document.body.removeChild(ta)
    }
    copied.value = true
    window.setTimeout(() => (copied.value = false), 1800)
  } catch {
    copyError.value = '复制失败，请手动选择复制'
  }
}
</script>

<template>
  <Teleport to="body">
    <Transition name="drawer">
      <div v-if="event" class="mask" @click.self="emit('close')">
        <aside class="drawer" role="dialog" aria-label="事件详情">
          <header class="head">
            <div class="t">
              <i class="bar" />
              事件详情
              <span class="en num">EVENT DETAIL</span>
            </div>
            <button type="button" class="close" aria-label="关闭" @click="emit('close')">×</button>
          </header>

          <div class="meta">
            <div class="cell">
              <span class="k">事件 ID</span>
              <span class="v num id">{{ event.eventId }}</span>
            </div>
            <button type="button" class="btn" @click="copyId">
              {{ copied ? '已复制 ✓' : '复制 eventId' }}
            </button>
          </div>
          <p v-if="copyError" class="copy-err">{{ copyError }}</p>

          <div class="grid">
            <div class="cell">
              <span class="k">设备</span>
              <span class="v num">{{ event.deviceId }}</span>
            </div>
            <div class="cell">
              <span class="k">类型</span>
              <span class="v">{{ event.eventType }}</span>
            </div>
            <div class="cell">
              <span class="k">时间</span>
              <span class="v num">{{ formatTimeMs(event.timestamp) }}</span>
            </div>
          </div>

          <div class="code-head">完整 JSON</div>
          <pre class="code" v-html="jsonHtml" />

          <footer class="foot">
            <span class="num">timestamp = {{ event.timestamp }}</span>
            <button type="button" class="btn primary" @click="emit('close')">关闭</button>
          </footer>
        </aside>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
.mask {
  position: fixed;
  inset: 0;
  z-index: 60;
  display: flex;
  justify-content: flex-end;
  background: rgba(3, 8, 18, 0.62);
  backdrop-filter: blur(3px);
}
.drawer {
  width: min(520px, 94vw);
  height: 100%;
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 16px 18px;
  border-left: 1px solid rgba(56, 189, 248, 0.3);
  background: linear-gradient(180deg, rgba(14, 26, 48, 0.96), rgba(7, 14, 28, 0.97));
  box-shadow: -24px 0 60px -30px rgba(0, 0, 0, 0.9);
  overflow-y: auto;
}
.head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.t {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  font-weight: 600;
  color: #e6f1ff;
}
.t .bar {
  width: 3px;
  height: 14px;
  border-radius: 2px;
  background: linear-gradient(180deg, var(--cyan), var(--ice));
}
.t .en {
  font-size: 10px;
  letter-spacing: 0.16em;
  color: var(--text-faint);
}
.close {
  appearance: none;
  border: 1px solid rgba(56, 189, 248, 0.25);
  background: rgba(56, 189, 248, 0.06);
  color: #b8d4ee;
  width: 26px;
  height: 26px;
  border-radius: 6px;
  font-size: 16px;
  line-height: 1;
  cursor: pointer;
}
.close:hover {
  background: rgba(56, 189, 248, 0.16);
  color: #fff;
}

.meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 8px;
  border: 1px solid rgba(56, 189, 248, 0.18);
  background: rgba(8, 16, 32, 0.5);
}
.cell {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}
.cell .k {
  font-size: 10px;
  color: var(--text-faint);
  letter-spacing: 0.06em;
}
.cell .v {
  font-size: 12px;
  color: #e3f0ff;
  word-break: break-all;
}
.cell .id {
  color: var(--cyan);
}
.copy-err {
  margin: -4px 0 0;
  font-size: 11px;
  color: var(--amber);
}

.grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}
.grid .cell {
  padding: 8px 10px;
  border-radius: 8px;
  border: 1px solid rgba(56, 189, 248, 0.12);
  background: rgba(8, 16, 32, 0.4);
}

.code-head {
  font-size: 11px;
  color: var(--text-dim);
  letter-spacing: 0.08em;
}
.code {
  margin: 0;
  flex: 1;
  min-height: 180px;
  padding: 12px 14px;
  border-radius: 8px;
  border: 1px solid rgba(56, 189, 248, 0.16);
  background: #060d1b;
  color: #cfe3f8;
  font-family: var(--font-mono);
  font-size: 12px;
  line-height: 1.6;
  overflow: auto;
  white-space: pre-wrap;
  word-break: break-all;
}

.foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  font-size: 11px;
  color: var(--text-faint);
}

.drawer-enter-active,
.drawer-leave-active {
  transition: opacity 0.22s ease;
}
.drawer-enter-active .drawer,
.drawer-leave-active .drawer {
  transition: transform 0.26s cubic-bezier(0.22, 1, 0.36, 1);
}
.drawer-enter-from,
.drawer-leave-to {
  opacity: 0;
}
.drawer-enter-from .drawer,
.drawer-leave-to .drawer {
  transform: translateX(100%);
}
</style>
