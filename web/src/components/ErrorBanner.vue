<script setup lang="ts">
defineProps<{
  message: string
  stale: boolean
  lastUpdated: number
}>()

defineEmits<{ (e: 'retry'): void }>()
</script>

<template>
  <div class="alert" role="alert">
    <svg class="ico" viewBox="0 0 24 24" aria-hidden="true">
      <path
        d="M12 3.6 22 20H2L12 3.6Z"
        fill="none"
        stroke="currentColor"
        stroke-width="1.6"
        stroke-linejoin="round"
      />
      <path d="M12 10v4.4M12 17.2v.2" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" />
    </svg>
    <div class="txt">
      <strong>接口请求失败：{{ message }}</strong>
      <span v-if="stale" class="num">界面保留上次数据（数据时间 {{ new Date(lastUpdated).toLocaleTimeString('zh-CN', { hour12: false }) }}）</span>
    </div>
    <button type="button" class="btn" @click="$emit('retry')">重试</button>
  </div>
</template>

<style scoped>
.alert {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 14px;
  border-radius: 8px;
  border: 1px solid rgba(251, 113, 133, 0.42);
  background: linear-gradient(90deg, rgba(251, 113, 133, 0.16), rgba(251, 191, 36, 0.08));
  color: #ffd9df;
  font-size: 12px;
  flex: none;
}
.ico {
  width: 18px;
  height: 18px;
  flex: none;
  color: var(--rose);
}
.txt {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 12px;
  align-items: baseline;
  min-width: 0;
  flex: 1;
}
.txt strong {
  font-weight: 600;
  color: #ffe4e8;
}
.txt span {
  color: #f3d6a4;
  font-size: 11px;
}
</style>
