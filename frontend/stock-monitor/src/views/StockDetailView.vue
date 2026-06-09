<script setup lang="ts">
import { ref, computed, watch, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import * as echarts from 'echarts'
import { getStockQuoteByCode, getStockKline, type TStockQuote, type KlinePoint } from '@/api'

const route = useRoute()
const router = useRouter()

// ==================== 股票信息（从API获取） ====================
interface StockInfo {
  name: string
  code: string
  price: number
  change: number
  pct: number
  market: string
  isUp: boolean
}

const marketType = computed(() => (route.params.market as string) || 'asia')
const stockCode = computed(() => (route.params.code as string) || '')

const stock = ref<StockInfo | null>(null)
const loading = ref(true)

async function fetchStockInfo() {
  if (!stockCode.value) {
    stock.value = null
    return
  }
  loading.value = true
  try {
    const quote: TStockQuote = await getStockQuoteByCode(stockCode.value)
    if (quote) {
      stock.value = {
        name: quote.stockName,
        code: quote.stockCode,
        price: quote.latestPrice,
        change: quote.changeAmount,
        pct: quote.changePercent,
        market: marketType.value,
        isUp: quote.changePercent >= 0,
      }
    } else {
      stock.value = null
    }
  } catch (e) {
    console.error('获取股票详情失败:', e)
    stock.value = null
  } finally {
    loading.value = false
  }
}

// ==================== K线数据（从API获取） ====================
const history = ref<KlinePoint[]>([])      // 30日日K（t_stock_quote）
const history7d = ref<KlinePoint[]>([])    // 7日日K（t_crawl_data 聚合，OHLC 更准）
const intraday = ref<KlinePoint[]>([])     // 当日分时

type TimeRange = '1d' | '7d' | '30d'
const timeRange = ref<TimeRange>('1d')

async function fetchKline(days: number) {
  if (!stockCode.value) return []
  try {
    const data = await getStockKline(stockCode.value, days)
    return data || []
  } catch (e) {
    console.error(`获取K线数据失败(days=${days}):`, e)
    return []
  }
}

async function loadData() {
  if (!stock.value) {
    history.value = []
    history7d.value = []
    intraday.value = []
    return
  }
  // 并行加载三种粒度的数据
  const [d30, d7, d1] = await Promise.all([
    fetchKline(30),  // 30日 → t_stock_quote
    fetchKline(7),   // 7日  → t_crawl_data 聚合
    fetchKline(1),   // 当日 → t_crawl_data 分时
  ])
  history.value = d30
  history7d.value = d7
  intraday.value = d1
}

// 根据 timeRange 选取数据
function getChartData() {
  if (timeRange.value === '1d') {
    return intraday.value.map((p) => ({
      label: p.date,
      price: p.close,
      volume: p.volume,
    }))
  }
  if (timeRange.value === '7d') {
    return history7d.value.map((d) => ({
      label: d.date,
      price: d.close,
      volume: d.volume,
      open: d.open,
    }))
  }
  return history.value.map((d) => ({
    label: d.date,
    price: d.close,
    volume: d.volume,
    open: d.open,
  }))
}

// ==================== 图例显示 ====================
const chartTitle = computed(() => {
  if (timeRange.value === '1d') return '分时走势（当日）'
  return `近${timeRange.value === '7d' ? '7' : '30'}日走势`
})

// ==================== 时间切换 ====================
function switchRange(r: TimeRange) {
  timeRange.value = r
}

// 股票切换时重新加载
watch(stockCode, () => {
  fetchStockInfo().then(() => loadData())
  timeRange.value = '1d'
})

// timeRange 或数据变化后重绘
watch([timeRange, history, history7d, intraday], () => {
  setTimeout(renderAllInOne, 50)
})

// ==================== 图表（一张三合一） ====================
let mainChart: echarts.ECharts | null = null

function renderAllInOne() {
  const el = document.getElementById('stock-main-chart')
  if (!el) return
  if (!mainChart) mainChart = echarts.init(el)

  const data = getChartData()
  if (!data.length) return

  const isIntraday = timeRange.value === '1d'
  const labels = data.map((d) => d.label)
  const prices = data.map((d) => d.price)
  const volumes = data.map((d) => d.volume)

  const upColor = '#e33b3b'
  const downColor = '#2ca02c'
  const firstPrice = prices[0]
  const lastPrice = prices[prices.length - 1]
  const priceColor = lastPrice >= firstPrice ? upColor : downColor

  const pcts = prices.map((p) => +(((p - firstPrice) / firstPrice) * 100).toFixed(2))
  const xInterval = isIntraday ? 29 : timeRange.value === '7d' ? 0 : 2

  const grid = { left: 70, right: 70, top: 15, bottom: 35 }

  mainChart.setOption(
    {
      tooltip: {
        trigger: 'axis',
        formatter: (params: any) => {
          const ps = Array.isArray(params) ? params : [params]
          let html = `<b>${ps[0]?.axisValue}</b><br/>`
          for (const p of ps) {
            if (p.seriesName === '价格') html += `价格: <b style="color:${priceColor}">${p.value}</b><br/>`
            if (p.seriesName === '涨跌幅') html += `涨跌幅: <b>${p.value}%</b><br/>`
            if (p.seriesName === '成交量') html += `成交量: <b>${volumes[p.dataIndex]}</b><br/>`
          }
          return html
        },
      },
      legend: { show: false },
      grid,
      xAxis: {
        type: 'category',
        data: labels,
        axisLabel: { color: '#888', fontSize: 10, interval: xInterval },
        axisLine: { lineStyle: { color: '#ddd' } },
        axisTick: { show: false },
      },
      yAxis: [
        {
          type: 'value',
          name: '价格',
          nameTextStyle: { color: '#888', fontSize: 10 },
          axisLabel: { color: '#888', fontSize: 10 },
          splitLine: { lineStyle: { color: '#f0f0f0', type: 'dashed' } },
          scale: isIntraday,
        },
        {
          type: 'value',
          name: '%',
          nameTextStyle: { color: '#ff9800', fontSize: 10 },
          axisLabel: { color: '#ff9800', fontSize: 10, formatter: '{value}%' },
          splitLine: { show: false },
        },
        // 成交量隐藏轴
        {
          type: 'value',
          show: false,
        },
      ],
      series: [
        {
          name: '价格',
          type: 'line',
          yAxisIndex: 0,
          data: prices,
          smooth: true,
          symbol: 'none',
          lineStyle: { color: priceColor, width: isIntraday ? 1.5 : 2.5 },
          itemStyle: { color: priceColor },
          areaStyle: {
            color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
              { offset: 0, color: priceColor === upColor ? 'rgba(227,59,59,0.2)' : 'rgba(44,160,44,0.15)' },
              { offset: 1, color: 'rgba(255,255,255,0)' },
            ]),
          },
        },
        {
          name: '涨跌幅',
          type: 'line',
          yAxisIndex: 1,
          data: pcts,
          smooth: true,
          symbol: 'none',
          lineStyle: { color: '#ff9800', width: 2, type: 'dashed' },
          itemStyle: { color: '#ff9800' },
        },
        // ③ 成交量 — 不绘制，仅用于 tooltip 展示（独立隐藏Y轴，不影响价格轴）
        {
          name: '成交量',
          type: 'line',
          yAxisIndex: 2,
          data: volumes,
          showSymbol: false,
          lineStyle: { opacity: 0, width: 0 },
          itemStyle: { opacity: 0 },
          areaStyle: { opacity: 0 },
        },
      ],
    },
    { notMerge: true },
  )
}

function handleResize() {
  mainChart?.resize()
}

function goBack() {
  router.push(`/market/${marketType.value}`)
}

function goHome() {
  router.push('/')
}

onMounted(async () => {
  await fetchStockInfo()
  await loadData()
  setTimeout(renderAllInOne, 200)
  window.addEventListener('resize', handleResize)
})
onUnmounted(() => {
  mainChart?.dispose()
  window.removeEventListener('resize', handleResize)
})
</script>

<template>
  <div class="stock-detail-page">
    <!-- 头部 -->
    <div class="detail-header">
      <button class="back-btn" @click="goBack">← 返回列表</button>
      <button class="home-btn" @click="goHome">🏠 行情总览</button>
    </div>

    <!-- 加载中 -->
    <div v-if="loading" class="not-found">
      <span class="nf-icon">⏳</span>
      <h2>加载中...</h2>
      <p>代码: {{ stockCode }}</p>
    </div>

    <!-- 找不到股票 -->
    <div v-else-if="!stock" class="not-found">
      <span class="nf-icon">🔍</span>
      <h2>未找到该股票</h2>
      <p>代码: {{ stockCode }}，市场: {{ marketType }}</p>
      <button @click="goBack" class="back-btn">返回列表</button>
    </div>

    <!-- 股票详情 -->
    <template v-else>
      <!-- 基本信息卡片 -->
      <div class="info-card">
        <div class="info-left">
          <span class="stock-name">{{ stock.name }}</span>
          <span class="stock-code">{{ stock.code }}</span>
          <span class="stock-market-tag">{{ marketType === 'asia' ? '亚洲' : marketType === 'europe' ? '欧洲' : marketType === 'americas' ? '美洲' : '澳洲' }}</span>
        </div>
        <div class="info-right">
          <div class="info-price" :style="{ color: stock.isUp ? '#e33b3b' : '#2ca02c' }">
            {{ stock.price.toLocaleString() }}
          </div>
          <div class="info-change-row">
            <span class="info-change" :style="{ color: stock.isUp ? '#e33b3b' : '#2ca02c' }">
              {{ stock.change >= 0 ? '+' : '' }}{{ stock.change }}
            </span>
            <span class="info-pct" :class="stock.isUp ? 'up' : 'down'">
              {{ stock.pct >= 0 ? '+' : '' }}{{ stock.pct }}%
            </span>
          </div>
        </div>
        <div class="info-stats">
          <div class="info-stat">
            <span class="stat-label">30日最高</span>
            <span class="stat-value high">{{ history.length > 0 ? Math.max(...history.map((d) => d.high)).toFixed(2) : '--' }}</span>
          </div>
          <div class="info-stat">
            <span class="stat-label">30日最低</span>
            <span class="stat-value low">{{ history.length > 0 ? Math.min(...history.map((d) => d.low)).toFixed(2) : '--' }}</span>
          </div>
          <div class="info-stat">
            <span class="stat-label">30日均量</span>
            <span class="stat-value">{{ history.length > 0 ? (history.reduce((s, d) => s + d.volume, 0) / history.length).toFixed(1) : '--' }}</span>
          </div>
        </div>
      </div>

      <!-- 图表区：三合一 -->
      <div class="chart-card main-chart-card">
        <div class="chart-header-row">
          <span class="chart-title">{{ chartTitle }}</span>
          <div class="range-switcher">
            <button
              v-for="r in (['1d','7d','30d'] as TimeRange[])"
              :key="r"
              class="range-btn"
              :class="{ active: timeRange === r }"
              @click="switchRange(r)"
            >
              {{ r === '1d' ? '当天' : r === '7d' ? '7天' : '30天' }}
            </button>
          </div>
        </div>
        <div id="stock-main-chart" class="chart-box chart-main"></div>
      </div>

      <!-- 30日明细表 -->
      <div class="table-card">
        <div class="chart-title">📋 30日历史明细</div>
        <div class="history-table-wrap">
          <table class="history-table">
            <thead>
              <tr>
                <th>日期</th>
                <th>开盘</th>
                <th>收盘</th>
                <th>最高</th>
                <th>最低</th>
                <th>涨跌幅</th>
                <th>成交量(亿)</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="(d, i) in [...history].reverse().slice(0, 30)" :key="i">
                <td>{{ d.date }}</td>
                <td>{{ d.open }}</td>
                <td :style="{ color: d.close >= d.open ? '#e33b3b' : '#2ca02c' }">{{ d.close }}</td>
                <td style="color:#e33b3b">{{ d.high }}</td>
                <td style="color:#2ca02c">{{ d.low }}</td>
                <td :style="{ color: d.pct >= 0 ? '#e33b3b' : '#2ca02c', fontWeight: '600' }">
                  {{ d.pct >= 0 ? '+' : '' }}{{ d.pct }}%
                </td>
                <td>{{ d.volume }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </template>
  </div>
</template>

<style scoped>
.stock-detail-page {
  max-width: 1200px;
  margin: 0 auto;
  padding: 20px;
}

/* 头部导航 */
.detail-header {
  display: flex;
  gap: 10px;
  margin-bottom: 16px;
}

.back-btn, .home-btn {
  padding: 6px 16px;
  border: 1px solid #d9d9d9;
  background: #fff;
  border-radius: 4px;
  cursor: pointer;
  font-size: 13px;
  color: #666;
  transition: all 0.2s;
}

.back-btn:hover, .home-btn:hover {
  color: #c8102e;
  border-color: #c8102e;
}

/* 未找到 */
.not-found {
  text-align: center;
  padding: 80px 0;
  color: #999;
}

.nf-icon { font-size: 48px; display: block; margin-bottom: 16px; }
.not-found h2 { color: #333; margin-bottom: 8px; }

/* 信息卡片 */
.info-card {
  background: #fff;
  border: 1px solid #e8e8e8;
  border-radius: 8px;
  padding: 24px;
  display: flex;
  align-items: center;
  gap: 32px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}

.info-left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.stock-name {
  font-size: 22px;
  font-weight: 700;
  color: #1a1a1a;
}

.stock-code {
  font-size: 14px;
  color: #999;
  font-family: monospace;
}

.stock-market-tag {
  font-size: 11px;
  padding: 2px 8px;
  border-radius: 3px;
  background: #f0f5ff;
  color: #2b6de9;
}

.info-right {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
}

.info-price {
  font-size: 32px;
  font-weight: 700;
  font-family: 'Consolas', 'Monaco', monospace;
  line-height: 1.2;
}

.info-change-row {
  display: flex;
  gap: 8px;
  align-items: center;
}

.info-change {
  font-size: 16px;
  font-family: monospace;
}

.info-pct {
  font-size: 14px;
  font-weight: 700;
  padding: 2px 8px;
  border-radius: 4px;
  font-family: monospace;
}

.info-pct.up { background: #fff0f0; color: #e33b3b; }
.info-pct.down { background: #f0fff0; color: #2ca02c; }

.info-stats {
  display: flex;
  gap: 24px;
  margin-left: auto;
}

.info-stat {
  text-align: center;
}

.stat-label {
  display: block;
  font-size: 11px;
  color: #999;
  margin-bottom: 4px;
}

.stat-value {
  font-size: 15px;
  font-weight: 600;
  color: #333;
  font-family: monospace;
}

.stat-value.high { color: #e33b3b; }
.stat-value.low { color: #2ca02c; }

/* 图表区 */
.main-chart-card {
  background: #fff;
  border: 1px solid #e8e8e8;
  border-radius: 6px;
  padding: 16px;
  margin-bottom: 16px;
}

.chart-header-row {
  display: flex;
  align-items: center;
  gap: 16px;
  padding-bottom: 10px;
  margin-bottom: 10px;
  border-bottom: 1px solid #eee;
  flex-wrap: wrap;
}

.chart-title {
  font-size: 15px;
  font-weight: 700;
  color: #333;
}

/* 时间段切换按钮 */
.range-switcher {
  display: flex;
  gap: 0;
  border: 1px solid #d9d9d9;
  border-radius: 4px;
  overflow: hidden;
}

.range-btn {
  padding: 4px 14px;
  border: none;
  background: #fff;
  font-size: 12px;
  color: #666;
  cursor: pointer;
  transition: all 0.15s;
  border-right: 1px solid #eee;
}

.range-btn:last-child { border-right: none; }

.range-btn:hover { background: #f5f5f5; }

.range-btn.active {
  background: #c8102e;
  color: #fff;
  font-weight: 600;
}

.chart-box { width: 100%; }
.chart-main { height: 480px; }

/* 历史明细表 */
.table-card {
  background: #fff;
  border: 1px solid #e8e8e8;
  border-radius: 6px;
  padding: 16px;
}

.history-table-wrap {
  max-height: 500px;
  overflow-y: auto;
}

.history-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 12px;
}

.history-table thead th {
  background: #f7f8fa;
  color: #888;
  font-weight: 500;
  padding: 8px;
  text-align: right;
  border-bottom: 2px solid #e8e8e8;
  position: sticky;
  top: 0;
  z-index: 1;
}

.history-table thead th:first-child { text-align: left; }

.history-table tbody td {
  padding: 6px 8px;
  text-align: right;
  border-bottom: 1px solid #f5f5f5;
  font-family: 'Consolas', 'Monaco', monospace;
}

.history-table tbody td:first-child {
  text-align: left;
  font-family: 'Microsoft YaHei', sans-serif;
  color: #666;
}

.history-table tbody tr:hover { background: #fafafa; }

@media (max-width: 768px) {
  .info-card { flex-direction: column; align-items: flex-start; }
  .info-stats { margin-left: 0; }
  .info-right { align-items: flex-start; }
}
</style>
