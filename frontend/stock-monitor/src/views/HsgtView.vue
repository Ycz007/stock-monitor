<script setup lang="ts">
import { ref, watch, onMounted, onUnmounted } from 'vue'
import * as echarts from 'echarts'
import { getHsgtDetail, getHsgtHistory, type THsgtTrend, type HsgtHistoryPoint } from '@/api/index'
import { useAutoRefresh } from '@/composables/useAutoRefresh'

const { loading, data: todayData, onMouseEnter, onMouseLeave } = useAutoRefresh<THsgtTrend[]>(
  getHsgtDetail,
  10000,
)

const historyData = ref<HsgtHistoryPoint[]>([])
const historyDays = ref(30)

async function fetchHistory(force = false) {
  try {
    historyData.value = await getHsgtHistory(historyDays.value, force)
  } catch (e) {
    console.error('获取港股通历史数据失败:', e)
  }
}

// 手动强制刷新（重爬）
async function forceRefresh() {
  todayData.value = await getHsgtDetail(true)
  await fetchHistory(true)
}

// ==================== 30日趋势图 ====================
let trendChart: echarts.ECharts | null = null

function renderTrendChart() {
  const el = document.getElementById('hsgt-trend-chart')
  if (!el) return
  if (!trendChart) trendChart = echarts.init(el)

  if (!historyData.value?.length) return

  const dates = historyData.value.map((d) => d.date)
  const north = historyData.value.map((d) => d.northNet)
  const south = historyData.value.map((d) => d.southNet)
  const total = historyData.value.map((d) => d.balance)

  trendChart.setOption(
    {
      tooltip: { trigger: 'axis' },
      legend: {
        data: ['北向净流入', '南向净流入', '成交总额'],
        bottom: 0,
        textStyle: { color: '#666' },
      },
      grid: { left: 60, right: 20, top: 15, bottom: 40 },
      xAxis: {
        type: 'category',
        data: dates,
        axisLabel: { color: '#666', fontSize: 10, interval: Math.floor(dates.length / 8) },
        axisLine: { lineStyle: { color: '#ccc' } },
      },
      yAxis: {
        type: 'value',
        name: '亿元',
        axisLabel: { color: '#666' },
        splitLine: { lineStyle: { color: '#eee', type: 'dashed' } },
      },
      series: [
        {
          name: '北向净流入',
          type: 'line',
          data: north,
          smooth: true,
          symbol: 'none',
          lineStyle: { color: '#e33b3b', width: 2 },
          areaStyle: { color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(227,59,59,0.15)' },
            { offset: 1, color: 'rgba(227,59,59,0)' },
          ])},
        },
        {
          name: '南向净流入',
          type: 'line',
          data: south,
          smooth: true,
          symbol: 'none',
          lineStyle: { color: '#2ca02c', width: 2 },
          areaStyle: { color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(44,160,44,0.15)' },
            { offset: 1, color: 'rgba(44,160,44,0)' },
          ])},
        },
        {
          name: '成交总额',
          type: 'bar',
          data: total,
          barWidth: '60%',
          itemStyle: { color: 'rgba(43,109,233,0.15)' },
        },
      ],
    },
    { notMerge: true },
  )
}

// ==================== 今日对比图 ====================
let todayChart: echarts.ECharts | null = null

function renderTodayChart() {
  const el = document.getElementById('hsgt-today-chart')
  if (!el || !todayData.value) return
  if (!todayChart) todayChart = echarts.init(el)

  const cats = todayData.value.map(
    (d) => (d.direction === 'N' ? '北向' : '南向') + (d.market === 'SH' ? '沪' : '深'),
  )
  const nets = todayData.value.map((d) => d.netInflow)
  const bals = todayData.value.map((d) => d.balance)

  todayChart.setOption(
    {
      tooltip: { trigger: 'axis' },
      legend: {
        data: ['净买额', '成交总额'],
        bottom: 0,
        textStyle: { color: '#666', fontSize: 11 },
      },
      grid: { left: 60, right: 30, top: 10, bottom: 40 },
      xAxis: {
        type: 'category',
        data: cats,
        axisLabel: { color: '#666', fontSize: 12 },
        axisLine: { lineStyle: { color: '#ccc' } },
      },
      yAxis: [
        { type: 'value', name: '亿元', axisLabel: { color: '#666' }, splitLine: { lineStyle: { color: '#eee' } } },
        { type: 'value', name: '亿元', axisLabel: { color: '#666' }, splitLine: { show: false } },
      ],
      barCategoryGap: '50%',
      series: [
        {
          name: '净买额',
          type: 'bar',
          data: nets,
          barCategoryGap: '50%',
          itemStyle: {
            color: (p: any) => (p.value >= 0 ? '#e33b3b' : '#2ca02c'),
          },
          label: { show: true, position: 'top', color: '#666', fontSize: 10 },
        },
        {
          name: '成交总额',
          type: 'bar',
          yAxisIndex: 1,
          data: bals,
          itemStyle: { color: 'rgba(43,109,233,0.3)' },
          barGap: '10%',
        },
      ],
    },
    { notMerge: true },
  )
}

watch([historyData, todayData], () => {
  setTimeout(() => {
    renderTrendChart()
    renderTodayChart()
  }, 50)
})

function switchDays(days: number) {
  historyDays.value = days
  fetchHistory()
}

function handleResize() {
  trendChart?.resize()
  todayChart?.resize()
}

onMounted(() => {
  fetchHistory()
  window.addEventListener('resize', handleResize)
})
onUnmounted(() => {
  trendChart?.dispose()
  todayChart?.dispose()
  window.removeEventListener('resize', handleResize)
})
</script>

<template>
  <div class="page-container" @mouseenter="onMouseEnter" @mouseleave="onMouseLeave">
    <div class="page-header">
      <div class="page-header-left">
        <h2 class="page-title">港股通动向</h2>
        <span class="page-desc">沪港通 / 深港通 资金流向监控</span>
      </div>
      <div class="header-right">
        <span v-for="d in [7, 30, 60]" :key="d"
              class="days-btn"
              :class="{ active: historyDays === d }"
              @click="switchDays(d)">近{{ d }}日</span>
        <button class="inline-refresh-btn" @click="forceRefresh">
          <span class="refresh-icon">⟳</span> 刷新
        </button>
      </div>
    </div>

    <!-- 趋势图 -->
    <div class="chart-card full-width">
      <div class="chart-card-header">
        📈 近{{ historyDays }}日趋势
        <span class="header-note">北向(红) = 外资流入A股, 南向(绿) = 内资流入港股</span>
      </div>
      <div class="chart-body trend" v-loading="loading">
        <div id="hsgt-trend-chart" style="height: 100%; width: 100%"></div>
      </div>
    </div>

    <div class="charts-row">
      <!-- 今日对比 -->
      <div class="chart-card">
        <div class="chart-card-header">📊 今日资金流向对比</div>
        <div class="chart-body" v-loading="loading">
          <div id="hsgt-today-chart" style="height: 100%; width: 100%"></div>
        </div>
      </div>

      <!-- 今日汇总卡片 -->
      <div class="summary-col">
        <div class="summary-card up" v-for="(item, idx) in todayData?.filter(d => d.netInflow >= 0) ?? []" :key="'up'+idx">
          <span class="s-label">{{ item.direction === 'N' ? '北向' : '南向' }}{{ item.market === 'SH' ? '沪' : '深' }}</span>
          <span class="s-value">+{{ item.netInflow?.toFixed(1) }}亿</span>
          <span class="s-bal">总额 {{ item.balance?.toFixed(1) }}亿</span>
        </div>
        <div class="summary-card down" v-for="(item, idx) in todayData?.filter(d => d.netInflow < 0) ?? []" :key="'dn'+idx">
          <span class="s-label">{{ item.direction === 'N' ? '北向' : '南向' }}{{ item.market === 'SH' ? '沪' : '深' }}</span>
          <span class="s-value">{{ item.netInflow?.toFixed(1) }}亿</span>
          <span class="s-bal">总额 {{ item.balance?.toFixed(1) }}亿</span>
        </div>
      </div>
    </div>

    <!-- 数据明细表 -->
    <div class="table-card">
      <div class="chart-card-header">📋 历史资金明细</div>
      <el-table :data="historyData ?? []" stripe size="small" style="width: 100%" max-height="400">
        <el-table-column prop="tradeDate" label="日期" width="120" sortable />
        <el-table-column label="北向净流入(亿)" width="140" sortable>
          <template #default="{ row }">
            <span :style="{ color: row.northNet >= 0 ? '#e33b3b' : '#2ca02c', fontWeight: '600' }">
              {{ row.northNet >= 0 ? '+' : '' }}{{ row.northNet?.toFixed(1) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="南向净流入(亿)" width="140" sortable>
          <template #default="{ row }">
            <span :style="{ color: row.southNet >= 0 ? '#e33b3b' : '#2ca02c', fontWeight: '600' }">
              {{ row.southNet >= 0 ? '+' : '' }}{{ row.southNet?.toFixed(1) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="成交总额(亿)" width="140" sortable prop="balance" />
        <el-table-column label="净差额(亿)" min-width="130" sortable>
          <template #default="{ row }">
            <span :style="{ color: (row.northNet + row.southNet) >= 0 ? '#e33b3b' : '#2ca02c' }">
              {{ (row.northNet + row.southNet >= 0) ? '+' : '' }}{{ (row.northNet + row.southNet)?.toFixed(1) }}
            </span>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<style scoped>
.page-container {
  padding: 20px;
  max-width: 1400px;
  margin: 0 auto;
}

.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}

.page-header-left { display: flex; align-items: baseline; gap: 12px; }
.page-title { font-size: 20px; font-weight: 700; color: #1a1a1a; }
.page-desc { font-size: 13px; color: #999; }

.header-right { display: flex; align-items: center; gap: 8px; }
.days-btn {
  padding: 3px 10px;
  border: 1px solid #d9d9d9;
  border-radius: 3px;
  cursor: pointer;
  font-size: 12px;
  color: #666;
  background: #fff;
}
.days-btn.active { background: #c8102e; color: #fff; border-color: #c8102e; }

.inline-refresh-btn {
  display: flex; align-items: center; gap: 4px;
  padding: 4px 10px; border: 1px solid #d9d9d9;
  background: #fff; border-radius: 4px; cursor: pointer;
  font-size: 11px; color: #666;
}
.inline-refresh-btn:hover { color: #c8102e; border-color: #c8102e; }
.refresh-icon { font-size: 14px; }

/* 趋势图 */
.chart-card {
  background: #fff; border: 1px solid #e8e8e8;
  border-radius: 6px; padding: 16px;
}
.chart-card.full-width { margin-bottom: 16px; }
.chart-card-header {
  font-size: 14px; font-weight: 600; color: #333;
  padding-bottom: 10px; border-bottom: 1px solid #eee; margin-bottom: 10px;
}
.header-note { font-size: 11px; font-weight: 400; color: #999; margin-left: 8px; }
.chart-body { height: 320px; }
.chart-body.trend { height: 380px; }

/* 今日双栏 */
.charts-row { display: grid; grid-template-columns: 1.5fr 1fr; gap: 16px; margin-bottom: 16px; }

/* 汇总卡片 */
.summary-col { display: flex; flex-direction: column; gap: 8px; }
.summary-card {
  display: flex; align-items: center; justify-content: space-between;
  padding: 12px 16px; border-radius: 6px;
}
.summary-card.up { background: #fff5f5; border: 1px solid #ffe0e0; }
.summary-card.down { background: #f5fff5; border: 1px solid #e0ffe0; }
.s-label { font-size: 13px; font-weight: 600; color: #666; }
.s-value { font-size: 16px; font-weight: 700; }
.summary-card.up .s-value { color: #e33b3b; }
.summary-card.down .s-value { color: #2ca02c; }
.s-bal { font-size: 12px; color: #999; }

/* 明细表 */
.table-card { background: #fff; border: 1px solid #e8e8e8; border-radius: 6px; padding: 16px; }

@media (max-width: 900px) {
  .charts-row { grid-template-columns: 1fr; }
}
</style>
