<script setup lang="ts">
import { ref, computed, watch, onMounted, onUnmounted } from 'vue'
import * as echarts from 'echarts'
import { getStockQuoteList, type TStockQuote } from '@/api/index'

const loading = ref(false)
const refreshing = ref(false)
const allIndices = ref<TStockQuote[]>([])
const currentPage = ref(1)
const pageSize = 20
const paused = ref(false)
let timer: number | null = null
let chartInstance: echarts.ECharts | null = null

const pageRecords = computed(() => {
  const start = (currentPage.value - 1) * pageSize
  return allIndices.value.slice(start, start + pageSize)
})

const totalPages = computed(() => Math.max(1, Math.ceil(allIndices.value.length / pageSize)))

async function fetchData(force = false) {
  loading.value = true
  try {
    const list = await getStockQuoteList(undefined, force)
    allIndices.value = (list ?? []).filter(
      (q) => q.stockCode.startsWith('s_sh') || q.stockCode.startsWith('s_sz'),
    )
  } finally {
    loading.value = false
  }
}

async function forceRefresh() {
  refreshing.value = true
  await fetchData(true)
  setTimeout(() => { refreshing.value = false }, 600)
}

function renderChart() {
  const el = document.getElementById('china-index-chart')
  if (!el) return
  if (!chartInstance) {
    chartInstance = echarts.init(el)
  }
  const records = pageRecords.value
  if (records.length === 0) {
    chartInstance.clear()
    return
  }
  chartInstance.setOption(
    {
      tooltip: { trigger: 'axis' },
      legend: { data: ['最新价', '涨跌幅%'], bottom: 0, textStyle: { color: '#ccc' } },
      grid: { left: 60, right: 40, top: 20, bottom: 40 },
      xAxis: {
        type: 'category',
        data: records.map((r) => r.stockName),
        axisLabel: { color: '#ccc', fontSize: 10 },
      },
      yAxis: [
        { type: 'value', name: '价格', axisLabel: { color: '#ccc' } },
        { type: 'value', name: '%', axisLabel: { color: '#ccc' } },
      ],
      series: [
        {
          name: '最新价',
          type: 'line',
          data: records.map((r) => r.latestPrice),
          smooth: true,
          itemStyle: { color: '#ff6b6b' },
        },
        {
          name: '涨跌幅%',
          type: 'bar',
          yAxisIndex: 1,
          data: records.map((r) => r.changePercent),
          itemStyle: {
            color: (p: any) =>
              p.value >= 0 ? '#ef5350' : '#42a5f5',
          },
        },
      ],
    },
    { notMerge: true },
  )
}

watch(pageRecords, () => {
  setTimeout(renderChart, 50)
})

watch(allIndices, () => {
  currentPage.value = 1
})

// 自动翻页
function startPageTimer() {
  stopPageTimer()
  timer = window.setInterval(() => {
    if (!paused.value && totalPages.value > 1) {
      currentPage.value =
        currentPage.value >= totalPages.value ? 1 : currentPage.value + 1
    }
  }, 10000)
}
function stopPageTimer() {
  if (timer !== null) { clearInterval(timer); timer = null }
}

function onMouseEnter() { paused.value = true; stopPageTimer() }
function onMouseLeave() { paused.value = false; startPageTimer() }

function handleResize() { chartInstance?.resize() }
onMounted(() => { fetchData(); startPageTimer(); window.addEventListener('resize', handleResize) })
onUnmounted(() => { stopPageTimer(); chartInstance?.dispose(); window.removeEventListener('resize', handleResize) })
</script>

<template>
  <div class="card" @mouseenter="onMouseEnter" @mouseleave="onMouseLeave">
    <div class="card-header">
      <span class="card-title">中国指数</span>
      <div class="header-right">
        <span class="page-info" v-if="totalPages > 1">
          {{ currentPage }} / {{ totalPages }}
        </span>
        <button class="mini-refresh-btn" :class="{ spinning: refreshing }" @click.stop="forceRefresh" title="查看最新">
          ⟳
        </button>
      </div>
    </div>
    <div class="card-body" v-loading="loading">
      <div id="china-index-chart" style="height: 100%; width: 100%"></div>
    </div>
  </div>
</template>

<style scoped>
#china-index-chart { min-height: 220px }

.header-right {
  display: flex;
  align-items: center;
  gap: 8px;
}

.mini-refresh-btn {
  width: 24px;
  height: 24px;
  border: 1px solid rgba(255,255,255,0.15);
  background: transparent;
  color: rgba(255,255,255,0.6);
  cursor: pointer;
  border-radius: 50%;
  font-size: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all 0.15s;
}
.mini-refresh-btn:hover { color: #fff; border-color: rgba(255,255,255,0.4); }
.mini-refresh-btn.spinning { animation: spin 0.5s ease-in-out; pointer-events: none; }

@keyframes spin {
  from { transform: rotate(0deg); }
  to { transform: rotate(360deg); }
}
</style>
