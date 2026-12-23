// 通用格式化工具

const pad = (n: number, len = 2) => String(n).padStart(len, '0')

/** HH:mm:ss */
export function formatTime(ts: number): string {
  if (!ts) return '--:--:--'
  const d = new Date(ts)
  return `${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

/** HH:mm:ss.SSS */
export function formatTimeMs(ts: number): string {
  if (!ts) return '--:--:--.---'
  const d = new Date(ts)
  return `${formatTime(ts)}.${pad(d.getMilliseconds(), 3)}`
}

/** HH:mm */
export function formatHourMinute(ts: number): string {
  if (!ts) return '--:--'
  const d = new Date(ts)
  return `${pad(d.getHours())}:${pad(d.getMinutes())}`
}

/** YYYY-MM-DD */
export function formatDate(ts: number): string {
  const d = new Date(ts)
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

/** 相对时间：刚刚 / 12秒前 / 3分钟前 */
export function formatRelative(ts: number, now = Date.now()): string {
  if (!ts) return '--'
  const diff = Math.max(0, now - ts)
  if (diff < 1000) return '刚刚'
  if (diff < 60_000) return `${Math.floor(diff / 1000)}秒前`
  if (diff < 3_600_000) return `${Math.floor(diff / 60_000)}分钟前`
  if (diff < 86_400_000) return `${Math.floor(diff / 3_600_000)}小时前`
  return `${Math.floor(diff / 86_400_000)}天前`
}

/** 千分位整数 */
export function formatInt(n: number | null | undefined): string {
  if (n === null || n === undefined || Number.isNaN(n)) return '--'
  return Math.round(n).toLocaleString('en-US')
}

/** 保留小数，null 显示 -- */
export function formatNum(n: number | null | undefined, digits = 1): string {
  if (n === null || n === undefined || Number.isNaN(n)) return '--'
  return n.toFixed(digits)
}

/** 大数字紧凑展示：12.3K / 4.5M */
export function formatCompact(n: number | null | undefined): string {
  if (n === null || n === undefined || Number.isNaN(n)) return '--'
  const abs = Math.abs(n)
  if (abs >= 1_000_000) return `${(n / 1_000_000).toFixed(2)}M`
  if (abs >= 10_000) return `${(n / 1_000).toFixed(1)}K`
  return formatInt(n)
}

/** 从 payload 中提取数值字段 */
export function pickNumber(payload: Record<string, unknown>, key: string): number | null {
  const v = payload?.[key]
  if (typeof v === 'number' && Number.isFinite(v)) return v
  if (typeof v === 'string' && v.trim() !== '' && Number.isFinite(Number(v))) return Number(v)
  return null
}

/** payload 摘要：无关键字段时展示 JSON 片段 */
export function payloadSummary(payload: Record<string, unknown>): string {
  const keys = Object.keys(payload ?? {})
  if (!keys.length) return '{}'
  const raw = JSON.stringify(payload)
  return raw.length > 64 ? `${raw.slice(0, 61)}…` : raw
}

/** JSON 语法高亮（返回 HTML 字符串） */
export function highlightJson(value: unknown): string {
  const json = JSON.stringify(value, null, 2) ?? 'null'
  const escaped = json
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
  return escaped.replace(
    /("(\\u[a-zA-Z0-9]{4}|\\[^u]|[^\\"])*"(\s*:)?|\b(true|false|null)\b|-?\d+(?:\.\d*)?(?:[eE][+-]?\d+)?)/g,
    (match) => {
      let cls = 'json-number'
      if (/^"/.test(match)) cls = /:$/.test(match) ? 'json-key' : 'json-string'
      else if (/true|false/.test(match)) cls = 'json-boolean'
      else if (/null/.test(match)) cls = 'json-null'
      return `<span class="${cls}">${match}</span>`
    }
  )
}
