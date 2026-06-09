<script setup lang="ts">
import { ref, computed, watch, onMounted, onUnmounted, type Ref } from 'vue'
import { getNewStock, type TNewStock, type PageResult } from '@/api/index'

const loading = ref(false)
const pageResult: Ref<PageResult<TNewStock> | null> = ref(null)
const currentPage = ref(1)
const pageSize = 10
const paused = ref(false)
let timer: number | null = null

const totalPages = computed(() => pageResult.value?.pages ?? 1)

async function fetchData(force = false) {
  loading.value = true
  try {
    pageResult.value = await getNewStock(currentPage.value, pageSize, force)
  } finally {
    loading.value = false
  }
}

// 手动强制刷新（重爬）
function forceRefresh() {
  fetchData(true)
}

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

watch(currentPage, () => fetchData())

function onMouseEnter() { paused.value = true; stopPageTimer() }
function onMouseLeave() { paused.value = false; startPageTimer() }

function formatDate(d: string) {
  return d || '--'
}

// 计算倒计时天数
function countdownDays(listingDate: string) {
  if (!listingDate) return null
  const now = new Date()
  const target = new Date(listingDate)
  const diff = Math.ceil((target.getTime() - now.getTime()) / (1000 * 3600 * 24))
  return diff
}

function countdownText(days: number | null) {
  if (days === null) return '--'
  if (days < 0) return '已上市'
  if (days === 0) return '今日上市'
  return `距上市${days}天`
}

function countdownClass(days: number | null) {
  if (days === null) return ''
  if (days <= 0) return 'listed'
  if (days <= 3) return 'soon'
  return ''
}

// 本月统计
const thisMonthCount = computed(() => {
  if (!pageResult.value) return 0
  const now = new Date()
  const thisMonth = now.getMonth()
  const thisYear = now.getFullYear()
  return pageResult.value.records.filter((r) => {
    if (!r.listingDate) return false
    const d = new Date(r.listingDate)
    return d.getMonth() === thisMonth && d.getFullYear() === thisYear
  }).length
})

onMounted(() => { fetchData(); startPageTimer() })
onUnmounted(() => stopPageTimer())
</script>

<template>
  <div class="page-container" @mouseenter="onMouseEnter" @mouseleave="onMouseLeave">
    <div class="page-header">
      <div class="page-header-left">
        <h2 class="page-title">新股上市日历</h2>
        <span class="page-desc">A股IPO新股申购与上市日程</span>
      </div>
      <button class="inline-refresh-btn" @click="forceRefresh">
        <span class="refresh-icon">⟳</span>
        <span>查看最新</span>
      </button>
    </div>

    <!-- 统计卡片 -->
    <div class="stats-row">
      <div class="stat-card">
        <div class="stat-num">{{ pageResult?.total ?? 0 }}</div>
        <div class="stat-label">累计新股</div>
      </div>
      <div class="stat-card">
        <div class="stat-num">{{ thisMonthCount }}</div>
        <div class="stat-label">本月上市</div>
      </div>
      <div class="stat-card">
        <div class="stat-num">{{ totalPages }}</div>
        <div class="stat-label">总页数</div>
      </div>
      <div class="stat-card">
        <div class="stat-num">{{ currentPage }} / {{ totalPages }}</div>
        <div class="stat-label">当前页</div>
      </div>
    </div>

    <!-- 翻页控制 -->
    <div class="pagination-bar">
      <button :disabled="currentPage <= 1" @click="currentPage--" class="page-btn">上一页</button>
      <span class="page-indicator">{{ currentPage }} / {{ totalPages }}</span>
      <button :disabled="currentPage >= totalPages" @click="currentPage++" class="page-btn">下一页</button>
    </div>

    <!-- 数据表格 -->
    <div class="table-card">
      <div class="table-header">
        <span class="table-title">新股列表</span>
        <span class="table-info">共 {{ pageResult?.total ?? 0 }} 条记录</span>
      </div>
      <el-table
        :data="pageResult?.records ?? []"
        stripe
        size="small"
        style="width: 100%"
        v-loading="loading"
        max-height="500"
      >
        <el-table-column type="index" label="#" width="50" />
        <el-table-column prop="stockName" label="证券简称" min-width="100">
          <template #default="{ row }">
            <span class="stock-name-cell">{{ row.stockName }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="stockCode" label="代码" width="100" />
        <el-table-column label="上市日期" width="120" sortable>
          <template #default="{ row }">
            {{ formatDate(row.listingDate) }}
          </template>
        </el-table-column>
        <el-table-column label="倒计时" width="100">
          <template #default="{ row }">
            <span class="countdown-cell" :class="countdownClass(countdownDays(row.listingDate))">
              {{ countdownText(countdownDays(row.listingDate)) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="issuePrice" label="发行价" width="90" />
        <el-table-column prop="issuePe" label="发行PE" width="90" />
        <el-table-column prop="industry" label="行业" min-width="100" />
        <el-table-column label="市场" width="70">
          <template #default="{ row }">
            <el-tag :type="row.market === 'SH' ? 'danger' : 'primary'" size="small">
              {{ row.market === 'SH' ? '沪市' : '深市' }}
            </el-tag>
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
  margin-bottom: 20px;
}

.page-header-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.inline-refresh-btn {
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

.inline-refresh-btn:hover {
  color: #c8102e;
  border-color: #c8102e;
}

.refresh-icon {
  font-size: 14px;
  display: inline-block;
}

.page-title {
  font-size: 20px;
  font-weight: 700;
  color: #1a1a1a;
  display: inline-block;
  margin-right: 12px;
}

.page-desc {
  font-size: 13px;
  color: #999;
}

/* 统计卡片 */
.stats-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
  margin-bottom: 16px;
}

.stat-card {
  background: #fff;
  border: 1px solid #e8e8e8;
  border-radius: 6px;
  padding: 20px;
  text-align: center;
  transition: box-shadow 0.2s;
}

.stat-card:hover {
  box-shadow: 0 2px 12px rgba(0,0,0,0.08);
}

.stat-num {
  font-size: 28px;
  font-weight: 700;
  color: #c8102e;
  font-family: 'Consolas', monospace;
}

.stat-label {
  font-size: 12px;
  color: #999;
  margin-top: 4px;
}

/* 翻页条 */
.pagination-bar {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 16px;
  margin-bottom: 16px;
}

.page-btn {
  padding: 6px 20px;
  border: 1px solid #d9d9d9;
  background: #fff;
  border-radius: 4px;
  cursor: pointer;
  color: #333;
  font-size: 13px;
  transition: all 0.2s;
}

.page-btn:hover:not(:disabled) {
  color: #409eff;
  border-color: #409eff;
}

.page-btn:disabled {
  color: #ccc;
  cursor: not-allowed;
}

.page-indicator {
  font-size: 14px;
  color: #666;
  font-family: monospace;
}

/* 表格 */
.table-card {
  background: #fff;
  border: 1px solid #e8e8e8;
  border-radius: 6px;
  padding: 16px;
}

.table-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}

.table-title {
  font-size: 14px;
  font-weight: 600;
  color: #333;
}

.table-info {
  font-size: 12px;
  color: #999;
}

.stock-name-cell {
  font-weight: 500;
}

.countdown-cell {
  font-size: 12px;
  padding: 2px 6px;
  border-radius: 3px;
}

.countdown-cell.soon {
  color: #e33b3b;
  background: #fff0f0;
  font-weight: 600;
}

.countdown-cell.listed {
  color: #999;
}

@media (max-width: 768px) {
  .stats-row {
    grid-template-columns: repeat(2, 1fr);
  }
}
</style>
