<script setup lang="ts">
import { ref, watch, onMounted, onUnmounted } from 'vue'
import * as echarts from 'echarts'
import { getHsgtDetail, getHsgtHistory, type THsgtTrend, type HsgtHistoryPoint } from '@/api/index'
import { useAutoRefresh } from '@/composables/useAutoRefresh'

// 今日资金流向（4条柱子）
const { loading, data: todayData, onMouseEnter, onMouseLeave } = useAutoRefresh<THsgtTrend[]>(
  getHsgtDetail,
  10000,
)

// 30天历史趋势
const historyData = ref<HsgtHistoryPoint[]>([])

async function fetchHistory() {
  try {
    historyData.value = await getHsgtHistory(30)
  } catch (e) {
    console.error('获取港股通历史数据失败:', e)
  }
}

let chartInstance: echarts.ECharts | null = null

function renderChart() {
  const el = document.getElementById('hsgt-chart')
  if (!el) return
  if (!chartInstance) chartInstance = echarts.init(el)

  const option: echarts.EChartsOption = {
    tooltip: { trigger: 'axis' },
    legend: {
      data: ['北向净流入', '南向净流入', '净买额'],
      bottom: 0,
      textStyle: { color: '#ccc', fontSize: 10 },
    },
    grid: { left: 60, right: 20, top: 10, bottom: 40 },
    xAxis: {
      type: 'category',
      data: historyData.value?.map((d) => d.date) ?? [],
      axisLabel: { color: '#ccc', fontSize: 9, interval: 4 },
    },
    yAxis: {
      type: 'value',
      name: '亿元',
      axisLabel: { color: '#ccc', fontSize: 10 },
    },
    series: [
      // 北向净流入
      {
        name: '北向净流入',
        type: 'line',
        data: historyData.value?.map((d) => d.northNet) ?? [],
        smooth: true,
        symbol: 'none',
        lineStyle: { color: '#ef5350', width: 1.5 },
      },
      // 南向净流入
      {
        name: '南向净流入',
        type: 'line',
        data: historyData.value?.map((d) => d.southNet) ?? [],
        smooth: true,
        symbol: 'none',
        lineStyle: { color: '#42a5f5', width: 1.5 },
      },
      // 今日净买额柱子（叠加在趋势图上，通过 todayData 注入）
      {
        name: '净买额',
        type: 'bar',
        data: buildTodayOverlay(),
        barWidth: '40%',
        itemStyle: {
          color: (p: any) => (p.value >= 0 ? '#ef5350' : '#42a5f5'),
        },
      },
    ],
  }

  chartInstance.setOption(option, { notMerge: true })
}

/** 把今日4条数据注入到趋势图最后一天对应的位置 */
function buildTodayOverlay() {
  const len = historyData.value?.length ?? 0
  if (len === 0 || !todayData.value || todayData.value.length === 0) return []
  const arr = new Array(len).fill(null)
  const lastIdx = len - 1
  // 汇总北向+南向
  let total = 0
  for (const d of todayData.value) {
    total += d.netInflow ?? 0
  }
  arr[lastIdx] = Math.round(total * 100) / 100
  return arr
}

// chart title numbers
function todaySummary() {
  if (!todayData.value || todayData.value.length === 0) return { northNet: 0, southNet: 0, northBal: 0, southBal: 0 }
  let nn = 0, sn = 0, nb = 0, sb = 0
  for (const d of todayData.value) {
    if (d.direction === 'N') {
      nn += d.netInflow ?? 0
      nb += d.balance ?? 0
    } else {
      sn += d.netInflow ?? 0
      sb += d.balance ?? 0
    }
  }
  return { northNet: nn.toFixed(1), southNet: sn.toFixed(1), northBal: nb.toFixed(1), southBal: sb.toFixed(1) }
}

watch([historyData, todayData], () => {
  setTimeout(renderChart, 50)
})

function handleResize() { chartInstance?.resize() }

onMounted(() => {
  fetchHistory()
  window.addEventListener('resize', handleResize)
})
onUnmounted(() => {
  chartInstance?.dispose()
  window.removeEventListener('resize', handleResize)
})
</script>

<template>
  <div class="card" @mouseenter="onMouseEnter" @mouseleave="onMouseLeave">
    <div class="card-header">
      <span class="card-title">港股通动向</span>
      <div class="header-summary" v-if="todayData?.length">
        <span class="sum-item north">北向 {{ todaySummary().northNet }}亿</span>
        <span class="sum-item south">南向 {{ todaySummary().southNet }}亿</span>
      </div>
    </div>
    <div class="card-body" v-loading="loading">
      <div id="hsgt-chart" style="height: 100%; width: 100%"></div>
    </div>
  </div>
</template>

<style scoped>
#hsgt-chart { min-height: 220px }
.header-summary {
  display: flex;
  gap: 10px;
  font-size: 11px;
}
.sum-item.north { color: #ef5350; }
.sum-item.south { color: #42a5f5; }
</style>
