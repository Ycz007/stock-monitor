<script setup lang="ts">
import { ref, computed, watch, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getStockQuoteList, type TStockQuote } from '@/api'

const route = useRoute()
const router = useRouter()

// ==================== 市场配置 ====================
const marketConfig: Record<string, { title: string; icon: string; desc: string; apiMarket: string }> = {
  asia: { title: '亚洲股市', icon: '🌏', desc: 'A股 / 港股 / 亚太主要指数行情', apiMarket: 'ASIA' },
  europe: { title: '欧洲股市', icon: '🌍', desc: '欧洲主要股指实时行情', apiMarket: 'EUROPE' },
  americas: { title: '美洲股市', icon: '🌎', desc: '美股 / 美洲主要指数行情', apiMarket: 'AMERICA' },
  australia: { title: '澳洲股市', icon: '🦘', desc: '澳洲 / 新西兰股市行情', apiMarket: 'OCEANIA' },
}

interface StockItem {
  name: string
  code?: string
  price: string
  change: string
  pct: string
  isUp: boolean | null
  volume?: string
  high?: string
  low?: string
  open?: string
}

// ==================== 从API加载数据 ====================
const allData = ref<StockItem[]>([])
const loading = ref(false)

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

async function fetchData() {
  const cfg = config.value
  if (!cfg) return
  loading.value = true
  try {
    const data = await getStockQuoteList(cfg.apiMarket)
    allData.value = mapToStockItems(data || [])
  } catch (e) {
    console.error('获取行情数据失败:', e)
    allData.value = []
  } finally {
    loading.value = false
  }
}

const marketType = computed(() => (route.params.type as string) || 'asia')
const config = computed(() => marketConfig[marketType.value] || marketConfig.asia)

// 路由切换时重新加载
watch(marketType, () => {
  currentPage.value = 1
  searchText.value = ''
  fetchData()
})

onMounted(fetchData)

// ==================== 分页 ====================
const pageSize = 15
const currentPage = ref(1)

const totalPages = computed(() => Math.ceil(filteredData.value.length / pageSize))

function goPage(p: number) {
  if (p >= 1 && p <= totalPages.value) currentPage.value = p
}

// 搜索过滤
const searchText = ref('')
const filteredData = computed(() => {
  if (!searchText.value.trim()) return allData.value
  const kw = searchText.value.toLowerCase()
  return allData.value.filter(
    (s) => s.name.includes(kw) || (s.code && s.code.toLowerCase().includes(kw)),
  )
})

const filteredTotalPages = computed(() => Math.ceil(filteredData.value.length / pageSize))

const filteredPageData = computed(() => {
  const start = (currentPage.value - 1) * pageSize
  return filteredData.value.slice(start, start + pageSize)
})

// 切换搜索后重置页码
watch(searchText, () => { currentPage.value = 1 })

function stockColor(item: StockItem) {
  if (item.isUp === null) return '#333'
  return item.isUp ? '#e33b3b' : '#2ca02c'
}

function goBack() {
  router.push('/')
}

function goStockDetail(item: StockItem) {
  if (item.code) {
    router.push(`/stock/${marketType.value}/${item.code}`)
  }
}
</script>

<template>
  <div class="market-detail-page">
    <!-- 页面头部 -->
    <div class="detail-header">
      <button class="back-btn" @click="goBack">← 返回行情总览</button>
      <div class="header-info">
        <span class="header-icon">{{ config.icon }}</span>
        <span class="header-title">{{ config.title }}</span>
        <span class="header-desc">{{ config.desc }}</span>
      </div>
    </div>

    <!-- 搜索 + 统计 -->
    <div class="toolbar">
      <div class="search-box">
        <input
          v-model="searchText"
          type="text"
          placeholder="搜索名称或代码..."
          class="search-input"
        />
        <span class="search-icon">🔍</span>
      </div>
      <div class="stats">
        <span>共 {{ filteredData.length }} 只标的</span>
        <span class="stat-sep">|</span>
        <span class="stat-up">
          上涨 {{ filteredData.filter((s) => s.isUp === true).length }}
        </span>
        <span class="stat-sep">|</span>
        <span class="stat-down">
          下跌 {{ filteredData.filter((s) => s.isUp === false).length }}
        </span>
      </div>
    </div>

    <!-- 数据表格 -->
    <div class="table-wrapper">
      <table class="detail-table">
        <thead>
          <tr>
            <th class="th-num">#</th>
            <th class="th-name">名称</th>
            <th class="th-code">代码</th>
            <th class="th-price">最新价</th>
            <th class="th-change">涨跌额</th>
            <th class="th-pct">涨跌幅</th>
            <th class="th-open">开盘</th>
            <th class="th-high">最高</th>
            <th class="th-low">最低</th>
            <th class="th-vol">成交量</th>
          </tr>
        </thead>
        <tbody>
          <tr
            v-for="(item, idx) in filteredPageData"
            :key="item.code || item.name"
            class="data-row"
            :class="{ clickable: !!item.code }"
            @click="goStockDetail(item)"
          >
            <td class="td-num">{{ (currentPage - 1) * pageSize + idx + 1 }}</td>
            <td class="td-name">
              <span class="dot" :class="item.isUp ? 'dot-up' : 'dot-down'"></span>
              {{ item.name }}
            </td>
            <td class="td-code">{{ item.code || '--' }}</td>
            <td class="td-price" :style="{ color: stockColor(item) }">{{ item.price }}</td>
            <td class="td-change" :style="{ color: stockColor(item) }">{{ item.change }}</td>
            <td class="td-pct" :style="{ color: stockColor(item) }">{{ item.pct }}%</td>
            <td class="td-open">{{ item.open || '--' }}</td>
            <td class="td-high" :style="{ color: '#e33b3b' }">{{ item.high || '--' }}</td>
            <td class="td-low" :style="{ color: '#2ca02c' }">{{ item.low || '--' }}</td>
            <td class="td-vol">{{ item.volume || '--' }}</td>
          </tr>
          <tr v-if="filteredPageData.length === 0">
            <td colspan="10" class="empty-row">暂无匹配数据</td>
          </tr>
        </tbody>
      </table>
    </div>

    <!-- 分页 -->
    <div class="pagination-bar">
      <button :disabled="currentPage <= 1" @click="goPage(1)" class="page-btn">首页</button>
      <button :disabled="currentPage <= 1" @click="goPage(currentPage - 1)" class="page-btn">上一页</button>

      <template v-for="p in filteredTotalPages" :key="p">
        <button
          v-if="Math.abs(p - currentPage) <= 2 || p === 1 || p === filteredTotalPages"
          class="page-btn"
          :class="{ active: p === currentPage }"
          @click="goPage(p)"
        >
          {{ p }}
        </button>
        <span v-else-if="Math.abs(p - currentPage) === 3" class="page-ellipsis">...</span>
      </template>

      <button :disabled="currentPage >= filteredTotalPages" @click="goPage(currentPage + 1)" class="page-btn">下一页</button>
      <button :disabled="currentPage >= filteredTotalPages" @click="goPage(filteredTotalPages)" class="page-btn">末页</button>
      <span class="page-info">{{ currentPage }} / {{ filteredTotalPages }} 页</span>
    </div>
  </div>
</template>

<style scoped>
.market-detail-page {
  max-width: 1300px;
  margin: 0 auto;
  padding: 20px;
}

/* 头部 */
.detail-header {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 20px;
  padding-bottom: 16px;
  border-bottom: 2px solid #e8e8e8;
}

.back-btn {
  padding: 6px 16px;
  border: 1px solid #d9d9d9;
  background: #fff;
  border-radius: 4px;
  cursor: pointer;
  color: #666;
  font-size: 13px;
  white-space: nowrap;
  transition: all 0.2s;
}

.back-btn:hover {
  color: #c8102e;
  border-color: #c8102e;
}

.header-icon { font-size: 24px; }
.header-title { font-size: 22px; font-weight: 700; color: #1a1a1a; }
.header-desc { font-size: 13px; color: #999; margin-left: 8px; }

/* 工具栏 */
.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
  flex-wrap: wrap;
  gap: 12px;
}

.search-box {
  position: relative;
  width: 280px;
}

.search-input {
  width: 100%;
  padding: 8px 36px 8px 12px;
  border: 1px solid #d9d9d9;
  border-radius: 4px;
  font-size: 13px;
  outline: none;
  transition: border-color 0.2s;
}

.search-input:focus {
  border-color: #409eff;
}

.search-icon {
  position: absolute;
  right: 10px;
  top: 50%;
  transform: translateY(-50%);
  font-size: 14px;
  color: #999;
}

.stats {
  font-size: 13px;
  color: #666;
  display: flex;
  gap: 8px;
  align-items: center;
}

.stat-sep { color: #ddd; }
.stat-up { color: #e33b3b; font-weight: 600; }
.stat-down { color: #2ca02c; font-weight: 600; }

/* 表格 */
.table-wrapper {
  background: #fff;
  border: 1px solid #e8e8e8;
  border-radius: 6px;
  overflow-x: auto;
}

.detail-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
  min-width: 1000px;
}

.detail-table thead th {
  background: #f7f8fa;
  color: #888;
  font-weight: 500;
  padding: 10px 8px;
  text-align: right;
  border-bottom: 2px solid #e8e8e8;
  white-space: nowrap;
  position: sticky;
  top: 0;
}

.th-num, .th-name, .th-code { text-align: left; }

.detail-table tbody td {
  padding: 8px;
  text-align: right;
  border-bottom: 1px solid #f2f2f2;
  font-family: 'Consolas', 'Monaco', monospace;
  white-space: nowrap;
}

.td-num, .td-name, .td-code { text-align: left; }
.td-num { color: #bbb; font-size: 12px; }
.td-name { font-family: 'Microsoft YaHei', 'PingFang SC', sans-serif; }
.td-code { color: #999; font-size: 12px; }

.data-row:hover { background: #f5f7fa; }
.data-row.clickable { cursor: pointer; }
.data-row.clickable:hover { background: #eef2ff; }

.dot {
  display: inline-block;
  width: 6px; height: 6px;
  border-radius: 50%;
  margin-right: 5px;
  vertical-align: middle;
}
.dot-up { background: #e33b3b; }
.dot-down { background: #2ca02c; }

.empty-row {
  text-align: center !important;
  color: #bbb;
  padding: 60px 0 !important;
}

/* 分页 */
.pagination-bar {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  margin-top: 20px;
  flex-wrap: wrap;
}

.page-btn {
  min-width: 36px;
  height: 34px;
  padding: 0 10px;
  border: 1px solid #d9d9d9;
  background: #fff;
  border-radius: 4px;
  cursor: pointer;
  font-size: 13px;
  color: #333;
  transition: all 0.2s;
}

.page-btn:hover:not(:disabled):not(.active) {
  color: #409eff;
  border-color: #409eff;
}

.page-btn.active {
  background: #c8102e;
  color: #fff;
  border-color: #c8102e;
}

.page-btn:disabled {
  color: #ccc;
  cursor: not-allowed;
}

.page-ellipsis {
  padding: 0 4px;
  color: #999;
}

.page-info {
  margin-left: 8px;
  font-size: 13px;
  color: #999;
}

@media (max-width: 768px) {
  .toolbar { flex-direction: column; align-items: stretch; }
  .search-box { width: 100%; }
}
</style>
