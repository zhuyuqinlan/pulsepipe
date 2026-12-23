<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import type { InjectEventRequest } from '@/types'

const props = defineProps<{
  open: boolean
  submitting: boolean
}>()

const emit = defineEmits<{
  (e: 'close'): void
  (e: 'submit', body: InjectEventRequest): void
}>()

const form = reactive({
  deviceId: 'manual-001',
  temperature: 26.5,
  pressure: 101.3
})
const error = ref('')

watch(
  () => props.open,
  (v) => {
    if (v) {
      error.value = ''
      randomize(false)
    }
  }
)

function randomize(keepDevice = true) {
  if (!keepDevice) {
    const n = Math.floor(Math.random() * 900 + 100)
    form.deviceId = `manual-${n}`
  }
  form.temperature = +(18 + Math.random() * 22).toFixed(1)
  form.pressure = +(95 + Math.random() * 18).toFixed(1)
}

function randomDevice() {
  const n = Math.floor(Math.random() * 900 + 100)
  form.deviceId = `manual-${n}`
}

function submit() {
  const id = form.deviceId.trim()
  if (!id) {
    error.value = '请输入设备 ID'
    return
  }
  if (!Number.isFinite(Number(form.temperature)) || !Number.isFinite(Number(form.pressure))) {
    error.value = '温度与压力需为有效数字'
    return
  }
  error.value = ''
  emit('submit', {
    deviceId: id,
    payload: {
      temperature: Number(form.temperature),
      pressure: Number(form.pressure)
    }
  })
}
</script>

<template>
  <Teleport to="body">
    <Transition name="modal">
      <div v-if="open" class="mask" @click.self="emit('close')">
        <form class="modal" role="dialog" aria-label="注入测试事件" @submit.prevent="submit">
          <header class="head">
            <div class="t">
              <i class="bar" />
              注入测试事件
              <span class="en num">INJECT EVENT</span>
            </div>
            <button type="button" class="close" aria-label="关闭" @click="emit('close')">×</button>
          </header>

          <p class="tip">事件将经 HTTP 投递至 Kafka 管道，消费落库后在大屏自动体现。</p>

          <label class="field">
            <span class="k">设备 ID</span>
            <div class="with-btn">
              <input v-model="form.deviceId" class="num" type="text" placeholder="manual-001" />
              <button type="button" class="btn" @click="randomDevice">随机</button>
            </div>
          </label>

          <div class="two">
            <label class="field">
              <span class="k">温度（℃）</span>
              <input v-model.number="form.temperature" class="num" type="number" step="0.1" min="-50" max="150" />
            </label>
            <label class="field">
              <span class="k">压力（kPa）</span>
              <input v-model.number="form.pressure" class="num" type="number" step="0.1" min="0" max="500" />
            </label>
          </div>

          <div class="preview num">POST /api/events · {{ JSON.stringify({ deviceId: form.deviceId, payload: { temperature: Number(form.temperature), pressure: Number(form.pressure) } }) }}</div>

          <p v-if="error" class="err">{{ error }}</p>

          <footer class="foot">
            <button type="button" class="btn" @click="randomize(true)">随机生成</button>
            <div class="spacer" />
            <button type="button" class="btn" @click="emit('close')">取消</button>
            <button type="submit" class="btn primary" :disabled="submitting">
              {{ submitting ? '投递中…' : '投递事件' }}
            </button>
          </footer>
        </form>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
.mask {
  position: fixed;
  inset: 0;
  z-index: 70;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 16px;
  background: rgba(3, 8, 18, 0.66);
  backdrop-filter: blur(4px);
}
.modal {
  width: min(460px, 100%);
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 18px;
  border-radius: 12px;
  border: 1px solid rgba(56, 189, 248, 0.3);
  background: linear-gradient(180deg, rgba(16, 30, 54, 0.98), rgba(8, 15, 30, 0.98));
  box-shadow: 0 40px 80px -40px rgba(0, 0, 0, 0.95);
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
  font-size: 15px;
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
.tip {
  margin: 0;
  font-size: 12px;
  color: var(--text-dim);
  line-height: 1.5;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 5px;
  min-width: 0;
}
.field .k {
  font-size: 11px;
  color: var(--text-faint);
}
.with-btn {
  display: flex;
  gap: 8px;
}
.two {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}

input {
  flex: 1;
  min-width: 0;
  padding: 8px 10px;
  border-radius: 7px;
  border: 1px solid rgba(56, 189, 248, 0.22);
  background: rgba(6, 13, 27, 0.85);
  color: #eaf5ff;
  font-size: 13px;
  outline: none;
  transition: border-color 0.16s ease, box-shadow 0.16s ease;
}
input:focus {
  border-color: rgba(34, 211, 238, 0.7);
  box-shadow: 0 0 0 3px rgba(34, 211, 238, 0.12);
}

.preview {
  padding: 8px 10px;
  border-radius: 7px;
  border: 1px dashed rgba(56, 189, 248, 0.22);
  background: rgba(6, 13, 27, 0.6);
  font-size: 10px;
  color: var(--text-faint);
  word-break: break-all;
  line-height: 1.5;
}
.err {
  margin: 0;
  font-size: 12px;
  color: var(--rose);
}

.foot {
  display: flex;
  align-items: center;
  gap: 8px;
}
.spacer {
  flex: 1;
}

.modal-enter-active,
.modal-leave-active {
  transition: opacity 0.2s ease;
}
.modal-enter-active .modal,
.modal-leave-active .modal {
  transition: transform 0.24s cubic-bezier(0.22, 1, 0.36, 1);
}
.modal-enter-from,
.modal-leave-to {
  opacity: 0;
}
.modal-enter-from .modal,
.modal-leave-to .modal {
  transform: translateY(12px) scale(0.98);
}
</style>
