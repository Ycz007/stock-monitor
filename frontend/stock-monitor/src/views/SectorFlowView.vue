<script setup lang="ts">
import { ref, watch, onMounted, onUnmounted } from 'vue'
import * as echarts from 'echarts'
import { useAutoRefresh } from '@/composables/useAutoRefresh'
import { getSectorFlow, getSectorFlowAll, type SectorFlowData, type TSectorFlow } from '@/api/index'

const { loading, data, onMouseEnter, onMouseLeave, refresh } = useAutoRefresh<SectorFlowData>(
  getSectorFlow,
  10000,
)

// 手动强制刷新（重爬）
async function forceRefresh() {
  data.value = await getSectorFlow(true)
  await fetchAll(true)
}

// 完整数据表
const allSectors = ref<TSectorFlow[]>([])
const allLoading = ref(false)

async function fetchAll(force = false) {
  allLoading.value = true
  try {
    allSectors.value = await getSectorFlowAll(force)
  } catch {
    allSectors.value = []
  } finally {
    allLoading.value = false
  }
}

let chartInstance: echarts.ECharts | null = null

function pctColor(v: number) {
  return v >= 0 ? '#e33b3b' : '#2ca02c'
}

function pctText(v: number) {
  return (v >= 0 ? '+' : '') + (v ?? 0).toFixed(2) + '%'
}

function renderChart() {
  const el = document.getElementById('sector-flow-chart')
  if (!el || !data.value) return
  if (!chartInstance) chartInstance = echarts.init(el)

  const allSectors = [
    ...(data.value.topUp ?? []).map((s) => ({ ...s, type: '涨' })),
    ...(data.value.topDown ?? []).map((s) => ({ ...s, type: '跌' })),
  ].sort((a, b) => b.changePercent - a.changePercent)

  chartInstance.setOption(
    {
      tooltip: {
        trigger: 'axis',
        axisPointer: { type: 'shadow' },
        formatter: (p: any) => {
          const item = p[0]
          return `${item.name}<br/>涨跌幅: ${item.value.toFixed(2)}%`
        },
      },
      grid: { left: 100, right: 40, top: 10, bottom: 30 },
      xAxis: {
        type: 'value',
        name: '%',
        axisLabel: { color: '#666' },
        splitLine: { lineStyle: { color: '#eee' } },
      },
      yAxis: {
        type: 'category',
        data: allSectors.map((s) => s.sectorName),
        axisLabel: { color: '#333', fontSize: 11 },
        axisLine: { lineStyle: { color: '#ccc' } },
      },
      series: [
        {
          type: 'bar',
          data: allSectors.map((s) => ({
            value: s.changePercent,
            itemStyle: {
              color: s.changePercent >= 0 ? '#e33b3b' : '#2ca02c',
            },
          })),
          label: {
            show: true,
            position: 'right',
            color: '#666',
            fontSize: 10,
            formatter: (p: any) => p.value.toFixed(2) + '%',
          },
        },
      ],
    },
    { notMerge: true },
  )
}

watch(data, () => {
  setTimeout(renderChart, 50)
})

function handleResize() { chartInstance?.resize() }
onMounted(() => {
  window.addEventListener('resize', handleResize)
  fetchAll()
})
onUnmounted(() => {
  chartInstance?.dispose()
  window.removeEventListener('resize', handleResize)
})
</script>

<template>
  <div class="page-container" @mouseenter="onMouseEnter" @mouseleave="onMouseLeave">
    <div class="page-header">
      <div class="page-header-left">
        <h2 class="page-title">板块资金流</h2>
        <span class="page-desc">行业板块资金净流入/流出排行</span>
      </div>
      <button class="inline-refresh-btn" @click="forceRefresh">
        <span class="refresh-icon">⟳</span>
        <span>查看最新</span>
      </button>
    </div>

    <div class="content-grid">
      <!-- 图表 -->
      <div class="chart-card">
        <div class="chart-card-header">板块涨跌幅排行</div>
        <div class="chart-body" v-loading="loading">
          <div id="sector-flow-chart" style="height: 100%; width: 100%"></div>
        </div>
      </div>

      <!-- 涨幅榜 -->
      <div class="rank-card">
        <div class="rank-header up">
          <span>📈 涨幅榜 Top{{ data?.topUp?.length ?? 0 }}</span>
          <span class="rank-sub">净流入</span>
        </div>
        <div v-if="data?.topUp?.length">
          <div v-for="(s, i) in data.topUp" :key="s.id" class="rank-row">
            <span class="rank-num" :class="i < 3 ? 'top3' : ''">{{ i + 1 }}</span>
            <span class="rank-name">{{ s.sectorName }}</span>
            <span class="rank-val" :style="{ color: pctColor(s.changePercent) }">
              {{ pctText(s.changePercent) }}
            </span>
            <span class="rank-flow" v-if="s.mainNetInflow">
              {{ (s.mainNetInflow ?? 0).toFixed(2) }}亿
            </span>
          </div>
        </div>
        <div v-else class="empty-tip">暂无数据</div>
      </div>

      <!-- 跌幅榜 -->
      <div class="rank-card">
        <div class="rank-header down">
          <span>📉 跌幅榜 Top{{ data?.topDown?.length ?? 0 }}</span>
          <span class="rank-sub">净流出</span>
        </div>
        <div v-if="data?.topDown?.length">
          <div v-for="(s, i) in data.topDown" :key="s.id" class="rank-row">
            <span class="rank-num" :class="i < 3 ? 'top3' : ''">{{ i + 1 }}</span>
            <span class="rank-name">{{ s.sectorName }}</span>
            <span class="rank-val" :style="{ color: pctColor(s.changePercent) }">
              {{ pctText(s.changePercent) }}
            </span>
            <span class="rank-flow" v-if="s.mainNetInflow">
              {{ (s.mainNetInflow ?? 0).toFixed(2) }}亿
            </span>
          </div>
        </div>
        <div v-else class="empty-tip">暂无数据</div>
      </div>
    </div>

    <!-- 完整数据表 -->
    <div class="table-card">
      <div class="chart-card-header">全部板块资金流明细</div>
      <el-table
        :data="allSectors"
        stripe
        size="small"
        style="width: 100%"
        max-height="500"
        v-loading="allLoading"
      >
        <el-table-column prop="sectorName" label="板块名称" min-width="120" />
        <el-table-column prop="sectorCode" label="板块代码" width="100" />
        <el-table-column label="涨跌幅" width="100" sortable prop="changePercent">
          <template #default="{ row }">
            <span :style="{ color: pctColor(row.changePercent), fontWeight: 'bold' }">
              {{ pctText(row.changePercent) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="主力净流入(亿)" width="130" sortable prop="mainNetInflow">
          <template #default="{ row }">
            {{ row.mainNetInflow != null ? Number(row.mainNetInflow).toFixed(2) : '--' }}
          </template>
        </el-table-column>
        <el-table-column label="超大单净流入(亿)" width="140" sortable prop="superLargeNetInflow">
          <template #default="{ row }">
            {{ row.superLargeNetInflow != null ? Number(row.superLargeNetInflow).toFixed(2) : '--' }}
          </template>
        </el-table-column>
        <el-table-column label="大单净流入(亿)" width="130" sortable prop="largeNetInflow">
          <template #default="{ row }">
            {{ row.largeNetInflow != null ? Number(row.largeNetInflow).toFixed(2) : '--' }}
          </template>
        </el-table-column>
        <el-table-column prop="tradeDate" label="日期" width="110" />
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

.content-grid {
  display: grid;
  grid-template-columns: 2fr 1fr 1fr;
  gap: 16px;
  margin-bottom: 16px;
}

.chart-card, .rank-card {
  background: #fff;
  border: 1px solid #e8e8e8;
  border-radius: 6px;
  padding: 16px;
}

.chart-card-header {
  font-size: 14px;
  font-weight: 600;
  color: #333;
  padding-bottom: 10px;
  border-bottom: 1px solid #eee;
  margin-bottom: 10px;
}

.chart-body {
  height: 400px;
}

.rank-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 14px;
  font-weight: 600;
  padding-bottom: 10px;
  border-bottom: 1px solid #eee;
  margin-bottom: 8px;
}

.rank-header.up { color: #e33b3b; }
.rank-header.down { color: #2ca02c; }

.rank-sub { font-size: 11px; color: #999; font-weight: 400; }

.rank-row {
  display: flex;
  align-items: center;
  padding: 6px 0;
  border-bottom: 1px solid #f5f5f5;
  font-size: 13px;
}

.rank-num {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  border-radius: 4px;
  background: #f0f0f0;
  color: #999;
  font-size: 11px;
  font-weight: 600;
  margin-right: 8px;
  flex-shrink: 0;
}

.rank-num.top3 {
  background: #e33b3b;
  color: #fff;
}

.rank-name {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rank-val {
  font-weight: 700;
  font-family: monospace;
  margin: 0 8px;
}

.rank-flow {
  color: #999;
  font-size: 11px;
}

.empty-tip {
  text-align: center;
  color: #bbb;
  padding: 40px 0;
}

.table-card {
  background: #fff;
  border: 1px solid #e8e8e8;
  border-radius: 6px;
  padding: 16px;
}

@media (max-width: 1100px) {
  .content-grid {
    grid-template-columns: 1fr 1fr;
  }
}

@media (max-width: 768px) {
  .content-grid {
    grid-template-columns: 1fr;
  }
}
</style>
