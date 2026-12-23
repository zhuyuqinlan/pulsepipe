<script setup lang="ts">
import { computed } from 'vue'
import type { DashboardStats, NodeLevel, PipelineHealth } from '@/types'
import { formatInt } from '@/utils/format'

const props = defineProps<{
  health: PipelineHealth | null
  stats: DashboardStats | null
}>()

interface Metric {
  label: string
  value: string
  tone?: NodeLevel
}

interface NodeView {
  key: string
  title: string
  en: string
  level: NodeLevel
  statusText: string
  metrics: Metric[]
}

// 指标卡格式化
function n(v: number | null | undefined): string {
  return formatInt(v ?? 0)
}

const nodes = computed<NodeView[]>(() => {
  const h = props.health
  const mqtt = h?.mqtt
  const prod = h?.kafkaProducer
  const cons = h?.kafkaConsumer
  const db = h?.database ?? 'UNKNOWN'
  const rustfs = h?.rustfs

  // 设备侧
  const deviceLevel: NodeLevel = props.stats?.activeDevices ? 'up' : 'idle'

  // EMQX 接入
  const mqttLevel: NodeLevel = !mqtt
    ? 'idle'
    : !mqtt.connected
      ? 'down'
      : mqtt.queueDropped > 0 || mqtt.parseErrors > 0
        ? 'warn'
        : 'up'

  // Kafka 生产端
  const prodLevel: NodeLevel = !prod
    ? 'idle'
    : prod.failed > 0 && prod.sent === 0
      ? 'down'
      : prod.failed > 0
        ? 'warn'
        : 'up'

  // 消费端
  const consLevel: NodeLevel = !cons
    ? 'idle'
    : cons.droppedBatches > 0 && cons.batchesProcessed === 0
      ? 'down'
      : cons.droppedBatches > 0 || cons.retries > 0
        ? 'warn'
        : 'up'

  const dbLevel: NodeLevel = db === 'UP' ? 'up' : db === 'DOWN' ? 'down' : 'idle'

  const rsStatus = (rustfs?.status ?? 'UNKNOWN').toUpperCase()
  const rsLevel: NodeLevel =
    rsStatus === 'UP' ? 'up' : rsStatus === 'NOT_CONFIGURED' ? 'idle' : 'down'

  return [
    {
      key: 'device',
      title: '边缘设备',
      en: 'DEVICES · MQTT',
      level: deviceLevel,
      statusText: props.stats?.activeDevices ? '在线上报中' : '无活跃设备',
      metrics: [
        { label: '活跃设备', value: `${n(props.stats?.activeDevices)} 台` },
        { label: 'MQTT 消息', value: n(mqtt?.messagesReceived) },
        { label: '已入队', value: n(mqtt?.enqueued) }
      ]
    },
    {
      key: 'emqx',
      title: 'EMQX 接入',
      en: 'MQTT BROKER',
      level: mqttLevel,
      statusText: !mqtt ? '未知' : mqtt.connected ? (mqttLevel === 'warn' ? '有丢弃/解析错误' : '已连接') : '连接断开',
      metrics: [
        { label: '连接状态', value: mqtt?.connected ? 'CONNECTED' : 'DISCONNECTED', tone: mqtt?.connected ? 'up' : 'down' },
        { label: '队列长度', value: n(mqtt?.queueSize), tone: (mqtt?.queueSize ?? 0) > 1000 ? 'warn' : undefined },
        { label: '队列丢弃', value: n(mqtt?.queueDropped), tone: (mqtt?.queueDropped ?? 0) > 0 ? 'warn' : undefined },
        { label: '解析错误', value: n(mqtt?.parseErrors), tone: (mqtt?.parseErrors ?? 0) > 0 ? 'warn' : undefined }
      ]
    },
    {
      key: 'kafka',
      title: 'Kafka 队列',
      en: 'TOPIC · PRODUCER',
      level: prodLevel,
      statusText: prodLevel === 'down' ? '发送失败' : prodLevel === 'warn' ? '存在发送失败' : '发送正常',
      metrics: [
        { label: '已发送', value: n(prod?.sent) },
        { label: '发送失败', value: n(prod?.failed), tone: (prod?.failed ?? 0) > 0 ? 'warn' : undefined },
        { label: '发布错误', value: n(mqtt?.publishErrors), tone: (mqtt?.publishErrors ?? 0) > 0 ? 'warn' : undefined }
      ]
    },
    {
      key: 'consumer',
      title: '消费写入',
      en: 'CONSUMER GROUP',
      level: consLevel,
      statusText:
        consLevel === 'down' ? '批次全部丢弃' : consLevel === 'warn' ? '存在重试/丢弃' : '消费正常',
      metrics: [
        { label: '处理批次', value: n(cons?.batchesProcessed) },
        { label: '写入事件', value: n(cons?.eventsProcessed) },
        { label: '重试次数', value: n(cons?.retries), tone: (cons?.retries ?? 0) > 0 ? 'warn' : undefined },
        { label: '丢弃批次', value: n(cons?.droppedBatches), tone: (cons?.droppedBatches ?? 0) > 0 ? 'warn' : undefined }
      ]
    },
    {
      key: 'db',
      title: 'TimescaleDB',
      en: 'TIME-SERIES STORE',
      level: dbLevel,
      statusText: db === 'UP' ? '写入可用' : db === 'DOWN' ? '不可用' : '状态未知',
      metrics: [
        { label: '库状态', value: db, tone: dbLevel },
        { label: '累计落库', value: n(props.stats?.allTimeEvents) },
        { label: '畸形事件', value: n(cons?.malformed), tone: (cons?.malformed ?? 0) > 0 ? 'warn' : undefined }
      ]
    },
    rustfsNode.value
  ]
})

const rustfsNode = computed<NodeView>(() => {
  const rs = props.health?.rustfs
  const status = (rs?.status ?? 'UNKNOWN').toUpperCase()
  const level: NodeLevel = status === 'UP' ? 'up' : status === 'NOT_CONFIGURED' ? 'idle' : 'down'
  return {
    key: 'rustfs',
    title: 'RustFS 归档',
    en: 'OBJECT ARCHIVE',
    level,
    statusText: status === 'UP' ? '归档可用' : status === 'NOT_CONFIGURED' ? '未配置' : rs?.error ? '异常' : status,
    metrics: [
      { label: '状态', value: status, tone: level },
      { label: 'Bucket', value: rs?.bucket || '--' }
    ]
  }
})

// 连线等级：取两端较差的状态
const worst = (a: NodeLevel, b: NodeLevel): NodeLevel => {
  const order: Record<NodeLevel, number> = { up: 0, idle: 1, warn: 2, down: 3 }
  return order[a] >= order[b] ? a : b
}

const links = computed(() => {
  const list = nodes.value
  const out: NodeLevel[] = []
  for (let i = 0; i < list.length - 1; i++) out.push(worst(list[i].level, list[i + 1].level))
  return out
})
</script>

<template>
  <section class="panel topo">
    <i class="corner tl" /><i class="corner tr" /><i class="corner bl" /><i class="corner br" />
    <header class="panel-head">
      <div class="panel-title">
        <i class="bar" />
        管道链路拓扑
        <span class="en">PIPELINE TOPOLOGY</span>
      </div>
      <div class="panel-extra">
        <span class="legend"><i class="dot up" />正常</span>
        <span class="legend"><i class="dot warn" />降级/有丢弃</span>
        <span class="legend"><i class="dot down" />中断</span>
        <span class="legend"><i class="dot idle" />未配置</span>
      </div>
    </header>

    <div class="panel-body topo-body">
      <div class="flow">
        <template v-for="(node, i) in nodes" :key="node.key">
          <article class="node" :class="node.level">
            <div class="node-head">
              <div class="node-name">
                <span class="led" />
                <strong>{{ node.title }}</strong>
              </div>
              <span class="en num">{{ node.en }}</span>
            </div>
            <div class="node-status">{{ node.statusText }}</div>
            <ul class="metrics">
              <li v-for="m in node.metrics" :key="m.label">
                <span class="k">{{ m.label }}</span>
                <span class="v num" :class="m.tone">{{ m.value }}</span>
              </li>
            </ul>
          </article>

          <!-- 流向连线（最后一个节点为 RustFS 归档支路，使用虚线连接） -->
          <div
            v-if="i < nodes.length - 1"
            class="link"
            :class="[links[i], { archive: i === nodes.length - 2 }]"
            :title="i === nodes.length - 2 ? '归档支路（独立对象存储，非实时热链路必经）' : ''"
            aria-hidden="true"
          >
            <span class="rail"><i class="runner" /><i class="runner d2" /><i class="runner d3" /></span>
            <svg class="arrow" viewBox="0 0 12 12"><path d="M2 1.5 10 6 2 10.5Z" fill="currentColor" /></svg>
          </div>
        </template>
      </div>
    </div>
  </section>
</template>

<style scoped>
.topo {
  flex: none;
}
.topo-body {
  gap: 8px;
}

.legend {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  white-space: nowrap;
}
.dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
}
.dot.up {
  background: var(--green);
}
.dot.warn {
  background: var(--amber);
}
.dot.down {
  background: var(--rose);
}
.dot.idle {
  background: #64748b;
}

/* ===== 节点颜色变量 ===== */
.node {
  --c: var(--green);
  position: relative;
  flex: 1 1 0;
  min-width: 0;
  padding: 8px 10px;
  border-radius: 8px;
  border: 1px solid color-mix(in srgb, var(--c) 30%, transparent);
  background: linear-gradient(180deg, color-mix(in srgb, var(--c) 7%, rgba(14, 26, 48, 0.7)), rgba(10, 19, 36, 0.6));
  transition: border-color 0.3s ease, background 0.3s ease;
}
.node.warn {
  --c: var(--amber);
}
.node.down {
  --c: var(--rose);
}
.node.idle {
  --c: #7c8ea9;
}

.node::before {
  content: '';
  position: absolute;
  left: 10px;
  right: 10px;
  top: -1px;
  height: 1px;
  background: linear-gradient(90deg, transparent, var(--c), transparent);
  opacity: 0.75;
}

.node-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.node-name {
  display: flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
}
.node-name strong {
  font-size: 12px;
  font-weight: 600;
  color: #eaf5ff;
  white-space: nowrap;
}
.led {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  flex: none;
  background: var(--c);
  box-shadow: 0 0 10px var(--c);
  animation: pulse 2s ease-in-out infinite;
}
.node.down .led {
  animation-duration: 0.9s;
}
@keyframes pulse {
  0%,
  100% {
    opacity: 1;
    transform: scale(1);
  }
  50% {
    opacity: 0.45;
    transform: scale(0.85);
  }
}
.en {
  font-size: 9px;
  letter-spacing: 0.14em;
  color: var(--text-faint);
  white-space: nowrap;
}
.node-status {
  margin: 4px 0 6px;
  font-size: 11px;
  color: color-mix(in srgb, var(--c) 70%, #c8d8ee);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.metrics {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.metrics li {
  display: flex;
  flex-direction: column;
  gap: 1px;
  font-size: 11px;
}
.metrics .k {
  color: var(--text-faint);
  font-size: 10px;
  white-space: nowrap;
}
.metrics .v {
  font-size: 13px;
  font-weight: 600;
  text-align: left !important;
}
.metrics .v {
  color: #dcebfb;
  text-align: right;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.metrics .v.up {
  color: var(--green);
}
.metrics .v.warn {
  color: var(--amber);
}
.metrics .v.down {
  color: var(--rose);
}
.metrics .v.idle {
  color: #8ea3c0;
}
.metrics.inline {
  flex-direction: row;
  flex-wrap: wrap;
  gap: 4px 18px;
}
.metrics.inline li {
  gap: 6px;
}

/* ===== 流向连线 ===== */
.flow {
  display: flex;
  align-items: stretch;
  gap: 0;
}
.link {
  --c: var(--cyan);
  position: relative;
  flex: none;
  width: 20px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--c);
}
.link.warn {
  --c: var(--amber);
}
.link.down {
  --c: var(--rose);
}
.link.idle {
  --c: #55698a;
}
.rail {
  position: relative;
  flex: 1;
  height: 2px;
  border-radius: 2px;
  background: color-mix(in srgb, var(--c) 28%, transparent);
  overflow: hidden;
}
.runner {
  position: absolute;
  top: 0;
  left: -30%;
  width: 30%;
  height: 100%;
  border-radius: 2px;
  background: linear-gradient(90deg, transparent, var(--c), #ffffff);
  animation: run 1.8s linear infinite;
}
.runner.d2 {
  animation-delay: 0.6s;
}
.runner.d3 {
  animation-delay: 1.2s;
}
.link.down .runner,
.link.idle .runner {
  animation: none;
  opacity: 0;
}
.link.down .rail {
  background: repeating-linear-gradient(90deg, var(--c) 0 4px, transparent 4px 8px);
  opacity: 0.6;
}
@keyframes run {
  from {
    left: -30%;
  }
  to {
    left: 100%;
  }
}
.arrow {
  position: absolute;
  right: 1px;
  width: 9px;
  height: 9px;
  color: var(--c);
  filter: drop-shadow(0 0 4px color-mix(in srgb, var(--c) 60%, transparent));
}

/* 归档支路使用虚线，区分实时热链路 */
.link.archive .rail {
  background: repeating-linear-gradient(90deg, color-mix(in srgb, var(--c) 55%, transparent) 0 5px, transparent 5px 9px);
}
.link.archive .runner {
  animation-duration: 3.2s;
}

@media (max-width: 2400px) {
  .node > .node-head > .en {
    display: none;
  }
}
@media (max-width: 1180px) {
  .flow {
    flex-wrap: wrap;
    row-gap: 6px;
  }
  .node {
    flex: 1 1 calc(33.333% - 18px);
  }
  .link {
    width: 24px;
  }
}
</style>
