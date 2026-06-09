<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { getStockQuoteList, type TStockQuote } from '@/api'

// ==================== 刷新 ====================
const refreshing = ref(false)
const loading = ref(true)

async function fetchAllMarkets(force = false) {
  loading.value = true
  try {
    const all = await getStockQuoteList(undefined, force)
    if (all && all.length > 0) {
      chinaStocks.value = mapToStockItems(all.filter((s) => s.market === 'ASIA').slice(0, 25))
      europeStocks.value = mapToStockItems(all.filter((s) => s.market === 'EUROPE').slice(0, 25))
      americasStocks.value = mapToStockItems(all.filter((s) => s.market === 'AMERICA').slice(0, 25))
      australiaStocks.value = mapToStockItems(all.filter((s) => s.market === 'OCEANIA').slice(0, 25))
    }
  } catch (e) {
    console.error('获取行情数据失败:', e)
  } finally {
    loading.value = false
  }
}

function mapToStockItems(quotes: TStockQuote[]): StockItem[] {
  return quotes.map((q) => ({
    name: q.stockName,
    code: q.stockCode,
    price: formatPrice(q.latestPrice),
    change: formatChange(q.changeAmount),
    pct: formatPct(q.changePercent),
    isUp: q.changePercent != null ? q.changePercent >= 0 : null,
    open: formatPrice(q.openPrice),
    high: formatPrice(q.highPrice),
    low: formatPrice(q.lowPrice),
    volume: formatVolume(q.volume),
  }))
}

function formatPrice(v: number | null | undefined): string {
  if (v == null) return '--'
  if (Math.abs(v) >= 10000) return v.toLocaleString('zh-CN', { maximumFractionDigits: 2 })
  if (Math.abs(v) >= 1) return v.toFixed(2)
  return v.toFixed(4)
}

function formatChange(v: number | null | undefined): string {
  if (v == null) return '--'
  const sign = v >= 0 ? '+' : ''
  return sign + formatPrice(v)
}

function formatPct(v: number | null | undefined): string {
  if (v == null) return '--'
  const sign = v >= 0 ? '+' : ''
  return sign + v.toFixed(2)
}

function formatVolume(v: number | null | undefined): string {
  if (v == null) return '--'
  if (v >= 1e8) return (v / 1e8).toFixed(1) + '亿'
  if (v >= 1e4) return (v / 1e4).toFixed(1) + '万'
  return v.toFixed(0)
}

async function doRefresh() {
  refreshing.value = true
  await fetchAllMarkets(true)
  setTimeout(() => { refreshing.value = false }, 600)
}

// ==================== 全局时间 ====================
const beijingTime = ref('')
const londonTime = ref('')
const newyorkTime = ref('')
const sydneyTime = ref('')

function updateClocks() {
  const now = new Date()
  const fmt = (d: Date) => {
    const m = (d.getMonth() + 1).toString().padStart(2, '0')
    const day = d.getDate().toString().padStart(2, '0')
    const h = d.getHours().toString().padStart(2, '0')
    const min = d.getMinutes().toString().padStart(2, '0')
    const s = d.getSeconds().toString().padStart(2, '0')
    return `${m}月${day}日 ${h}:${min}:${s}`
  }
  const bj = new Date(now)
  const ld = new Date(now.getTime() - 8 * 3600000)
  const ny = new Date(now.getTime() - 13 * 3600000)
  const syd = new Date(now.getTime() + 2 * 3600000)
  beijingTime.value = fmt(bj)
  londonTime.value = fmt(ld)
  newyorkTime.value = fmt(ny)
  sydneyTime.value = fmt(syd)
}

let clockTimer: number | null = null

// ==================== 实时行情滚动资讯 ====================
const tickerItems = computed(() => {
  const result: string[] = []
  const pushTop = (stocks: StockItem[], emoji: string, take: number) => {
    stocks.slice(0, take).forEach((s) => {
      const dir = s.isUp ? '↑' : s.isUp === false ? '↓' : ''
      result.push(emoji + ' ' + s.name + ' ' + s.price + ' ' + dir + fmtChange(s.pct) + '%')
    })
  }
  pushTop(chinaStocks.value, '🇨🇳', 6)
  pushTop(europeStocks.value, '🇪🇺', 4)
  pushTop(americasStocks.value, '🇺🇸', 5)
  pushTop(australiaStocks.value, '🇦🇺', 3)
  return result
})

// ==================== 股市数据（从后端API获取） ====================
interface StockItem {
  name: string
  code?: string
  price: number | string
  change: number | string
  pct: number | string
  isUp: boolean | null
  open?: string
  high?: string
  low?: string
  volume?: string
}

const chinaStocks = ref<StockItem[]>([])
const europeStocks = ref<StockItem[]>([])
const americasStocks = ref<StockItem[]>([])
const australiaStocks = ref<StockItem[]>([])

function stockColor(item: StockItem) {
  if (item.isUp === null) return '#333'
  return item.isUp ? '#e33b3b' : '#2ca02c'
}

function fmtChange(v: number | string) {
  const s = String(v)
  if (s.startsWith('-') || s.startsWith('+')) return s
  return s
}

onMounted(() => {
  updateClocks()
  clockTimer = window.setInterval(updateClocks, 1000)
  fetchAllMarkets()
})

onUnmounted(() => {
  if (clockTimer) clearInterval(clockTimer)
})
</script>

<template>
  <div class="market-page">
    <!-- ===== 全局时间栏 ===== -->
    <div class="global-time-bar">
      <div class="time-left">
        <span class="time-item">
          <span class="time-label">北京</span>
          <span class="time-value">{{ beijingTime }}</span>
        </span>
        <span class="time-item">
          <span class="time-label">悉尼</span>
          <span class="time-value">{{ sydneyTime }}</span>
        </span>
        <span class="time-item">
          <span class="time-label">伦敦</span>
          <span class="time-value">{{ londonTime }}</span>
        </span>
        <span class="time-item">
          <span class="time-label">纽约</span>
          <span class="time-value">{{ newyorkTime }}</span>
        </span>
      </div>
      <button class="time-refresh-btn" :class="{ spinning: refreshing }" @click="doRefresh">
        <span class="refresh-icon">⟳</span>
        <span>查看最新</span>
      </button>
    </div>

    <!-- ===== 大宗商品滚动资讯 ===== -->
    <div class="commodity-ticker">
      <div class="ticker-wrap">
        <div class="ticker-track">
          <span v-for="(news, i) in tickerItems" :key="i" class="ticker-item">{{ news }}</span>
          <span v-for="(news, i) in tickerItems" :key="'dup-' + i" class="ticker-item">{{ news }}</span>
        </div>
      </div>
    </div>

    <!-- ===== 四栏布局 ===== -->
    <div class="market-grid">
      <!-- 左侧：中国股市（红框标注） -->
      <div class="market-col china-col">
        <div class="col-header">
          <span class="col-title">🌏 亚洲股市</span>
          <router-link to="/market/asia" class="more-link">更多&gt;&gt;</router-link>
        </div>
        <table class="stock-table">
          <thead>
            <tr>
              <th class="col-name">名称</th>
              <th class="col-price">最新价</th>
              <th class="col-change">涨跌额</th>
              <th class="col-pct">涨跌幅</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="item in chinaStocks" :key="item.name" class="stock-row">
              <td class="col-name">
                <span class="dot" :class="item.isUp ? 'dot-up' : 'dot-down'"></span>
                {{ item.name }}
              </td>
              <td class="col-price" :style="{ color: stockColor(item) }">{{ item.price }}</td>
              <td class="col-change" :style="{ color: stockColor(item) }">{{ fmtChange(item.change) }}</td>
              <td class="col-pct" :style="{ color: stockColor(item) }">{{ fmtChange(item.pct) }}%</td>
            </tr>
          </tbody>
        </table>
      </div>

      <!-- 中左：欧洲股市 -->
      <div class="market-col">
        <div class="col-header">
          <span class="col-title">🌍 欧洲股市</span>
          <router-link to="/market/europe" class="more-link">更多&gt;&gt;</router-link>
        </div>
        <table class="stock-table">
          <thead>
            <tr>
              <th class="col-name">名称</th>
              <th class="col-price">最新价</th>
              <th class="col-change">涨跌额</th>
              <th class="col-pct">涨跌幅</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="item in europeStocks" :key="item.name" class="stock-row">
              <td class="col-name">
                <span class="dot" :class="item.isUp ? 'dot-up' : 'dot-down'"></span>
                {{ item.name }}
              </td>
              <td class="col-price" :style="{ color: stockColor(item) }">{{ item.price }}</td>
              <td class="col-change" :style="{ color: stockColor(item) }">{{ fmtChange(item.change) }}</td>
              <td class="col-pct" :style="{ color: stockColor(item) }">{{ fmtChange(item.pct) }}%</td>
            </tr>
          </tbody>
        </table>
      </div>

      <!-- 中右：美洲股市 -->
      <div class="market-col">
        <div class="col-header">
          <span class="col-title">🌎 美洲股市</span>
          <router-link to="/market/americas" class="more-link">更多&gt;&gt;</router-link>
        </div>
        <table class="stock-table">
          <thead>
            <tr>
              <th class="col-name">名称</th>
              <th class="col-price">最新价</th>
              <th class="col-change">涨跌额</th>
              <th class="col-pct">涨跌幅</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="item in americasStocks" :key="item.name" class="stock-row">
              <td class="col-name">
                <span class="dot" :class="item.isUp ? 'dot-up' : 'dot-down'"></span>
                {{ item.name }}
              </td>
              <td class="col-price" :style="{ color: stockColor(item) }">{{ item.price }}</td>
              <td class="col-change" :style="{ color: stockColor(item) }">{{ fmtChange(item.change) }}</td>
              <td class="col-pct" :style="{ color: stockColor(item) }">{{ fmtChange(item.pct) }}%</td>
            </tr>
          </tbody>
        </table>
      </div>

      <!-- 右侧：澳洲股市 -->
      <div class="market-col">
        <div class="col-header">
          <span class="col-title">🦘 澳洲股市</span>
          <router-link to="/market/australia" class="more-link">更多&gt;&gt;</router-link>
        </div>
        <table class="stock-table">
          <thead>
            <tr>
              <th class="col-name">名称</th>
              <th class="col-price">最新价</th>
              <th class="col-change">涨跌额</th>
              <th class="col-pct">涨跌幅</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="item in australiaStocks" :key="item.name" class="stock-row">
              <td class="col-name">
                <span class="dot" :class="item.isUp ? 'dot-up' : 'dot-down'"></span>
                {{ item.name }}
              </td>
              <td class="col-price" :style="{ color: stockColor(item) }">{{ item.price }}</td>
              <td class="col-change" :style="{ color: stockColor(item) }">{{ fmtChange(item.change) }}</td>
              <td class="col-pct" :style="{ color: stockColor(item) }">{{ fmtChange(item.pct) }}%</td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  </div>
</template>

<style scoped>
/* ===== 页面容器 ===== */
.market-page {
  background: #f5f6fa;
  min-height: 100%;
  padding: 0;
}

/* ===== 全局时间栏 ===== */
.global-time-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 20px;
  background: #fff;
  border-bottom: 1px solid #e8e8e8;
  font-size: 12px;
}

.time-left {
  display: flex;
  align-items: center;
  gap: 24px;
}

.time-refresh-btn {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 4px 10px;
  border: 1px solid #d9d9d9;
  background: #fff;
  border-radius: 4px;
  cursor: pointer;
  font-size: 11px;
  color: #666;
  transition: all 0.15s;
  white-space: nowrap;
}

.time-refresh-btn:hover {
  color: #c8102e;
  border-color: #c8102e;
}

.refresh-icon {
  font-size: 14px;
  display: inline-block;
}

.time-refresh-btn.spinning .refresh-icon {
  animation: spin 0.5s ease-in-out;
}

@keyframes spin {
  from { transform: rotate(0deg); }
  to { transform: rotate(360deg); }
}

.time-label {
  color: #888;
  margin-right: 4px;
}

.time-value {
  color: #333;
  font-family: 'Consolas', 'Monaco', monospace;
  font-weight: 600;
}

/* ===== 大宗商品滚动资讯 ===== */
.commodity-ticker {
  background: #fff;
  border-bottom: 1px solid #e8e8e8;
  height: 32px;
  overflow: hidden;
  display: flex;
  align-items: center;
}

.ticker-wrap {
  width: 100%;
  overflow: hidden;
}

.ticker-track {
  display: flex;
  gap: 40px;
  animation: ticker-scroll 30s linear infinite;
  white-space: nowrap;
  padding: 0 20px;
}

.ticker-item {
  font-size: 12px;
  color: #666;
  flex-shrink: 0;
}

@keyframes ticker-scroll {
  0% { transform: translateX(0); }
  100% { transform: translateX(-50%); }
}

/* ===== 四栏布局 ===== */
.market-grid {
  display: grid;
  grid-template-columns: 1.2fr 1fr 1fr 1fr;
  gap: 1px;
  background: #e8e8e8;
  margin: 10px 10px 0 10px;
  border: 1px solid #e8e8e8;
}

.market-col {
  background: #fff;
  padding: 10px 12px;
  min-width: 0;
}

/* 中国股市红框标注 */
.china-col {
  border: 2px solid #e33b3b;
  position: relative;
}

/* ===== 列头 ===== */
.col-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-bottom: 8px;
  margin-bottom: 8px;
  border-bottom: 1px solid #eee;
}

.col-title {
  font-size: 14px;
  font-weight: 700;
  color: #1a1a1a;
}

.more-link {
  font-size: 12px;
  color: #2b6de9;
  text-decoration: none;
}

.more-link:hover {
  text-decoration: underline;
}

/* ===== 表格 ===== */
.stock-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 12px;
}

.stock-table thead th {
  background: #f7f8fa;
  color: #888;
  font-weight: 500;
  padding: 6px 4px;
  text-align: right;
  border-bottom: 1px solid #e8e8e8;
  white-space: nowrap;
}

.stock-table thead th.col-name {
  text-align: left;
}

.stock-table tbody td {
  padding: 5px 4px;
  text-align: right;
  border-bottom: 1px solid #f2f2f2;
  white-space: nowrap;
  font-family: 'Consolas', 'Monaco', 'Microsoft YaHei', monospace;
}

.stock-table tbody td.col-name {
  text-align: left;
  font-family: 'Microsoft YaHei', 'PingFang SC', sans-serif;
}

/* 圆点 */
.dot {
  display: inline-block;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  margin-right: 4px;
  vertical-align: middle;
}

.dot-up {
  background: #e33b3b;
}

.dot-down {
  background: #2ca02c;
}

.stock-row:hover {
  background: #f5f7fa;
}

/* ===== 响应式 ===== */
@media (max-width: 1400px) {
  .market-grid {
    grid-template-columns: 1fr 1fr;
  }
}

@media (max-width: 768px) {
  .market-grid {
    grid-template-columns: 1fr;
    margin: 6px;
  }
}
</style>
