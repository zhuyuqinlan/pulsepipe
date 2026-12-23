import { onBeforeUnmount, onMounted, shallowRef, watch, type Ref } from 'vue'
import * as echarts from 'echarts'

type EChartsOption = echarts.EChartsOption

/**
 * ECharts 组合式函数：负责实例创建、option 响应式更新、容器 resize 与销毁
 */
export function useChart(elRef: Ref<HTMLElement | null>, optionRef: Ref<EChartsOption>) {
  const chart = shallowRef<echarts.ECharts | null>(null)
  let observer: ResizeObserver | null = null

  function init() {
    if (!elRef.value) return
    chart.value = echarts.init(elRef.value, undefined, { renderer: 'canvas' })
    chart.value.setOption(optionRef.value, true)
  }

  function resize() {
    chart.value?.resize()
  }

  onMounted(() => {
    init()
    if (elRef.value && typeof ResizeObserver !== 'undefined') {
      observer = new ResizeObserver(() => resize())
      observer.observe(elRef.value)
    }
    window.addEventListener('resize', resize)
  })

  // option 变化时整体替换配置
  watch(
    optionRef,
    (opt) => {
      chart.value?.setOption(opt, { notMerge: true, lazyUpdate: true })
    },
    { deep: true }
  )

  onBeforeUnmount(() => {
    observer?.disconnect()
    window.removeEventListener('resize', resize)
    chart.value?.dispose()
    chart.value = null
  })

  return { chart, resize }
}
