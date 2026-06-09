<script setup lang="ts">
import { useAutoRefresh } from '@/composables/useAutoRefresh'
import { getSectorFlow, type SectorFlowData } from '@/api/index'

const { loading, data, onMouseEnter, onMouseLeave } = useAutoRefresh<SectorFlowData>(
  getSectorFlow,
  10000,
)

function pctColor(v: number) {
  return v >= 0 ? '#ef5350' : '#42a5f5'
}

function pctText(v: number) {
  return (v >= 0 ? '+' : '') + (v ?? 0).toFixed(2) + '%'
}
</script>

<template>
  <div class="card" @mouseenter="onMouseEnter" @mouseleave="onMouseLeave">
    <div class="card-header">
      <span class="card-title">板块资金流</span>
    </div>
    <div class="card-body sector-body" v-loading="loading">
      <div class="sector-col">
        <div class="sector-label up">
          <span>📈 涨幅 Top{{ data?.topUp?.length ?? 0 }}</span>
        </div>
        <div
          v-for="s in data?.topUp ?? []"
          :key="s.id"
          class="sector-row"
        >
          <span class="sector-name">{{ s.sectorName }}</span>
          <span class="sector-pct" :style="{ color: pctColor(s.changePercent) }">
            ↑ {{ pctText(s.changePercent) }}
          </span>
        </div>
        <div v-if="!data?.topUp?.length" class="empty-mini">暂无数据</div>
      </div>
      <div class="sector-col">
        <div class="sector-label down">
          <span>📉 跌幅 Top{{ data?.topDown?.length ?? 0 }}</span>
        </div>
        <div
          v-for="s in data?.topDown ?? []"
          :key="s.id"
          class="sector-row"
        >
          <span class="sector-name">{{ s.sectorName }}</span>
          <span class="sector-pct" :style="{ color: pctColor(s.changePercent) }">
            ↓ {{ pctText(s.changePercent) }}
          </span>
        </div>
        <div v-if="!data?.topDown?.length" class="empty-mini">暂无数据</div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.sector-body {
  display: flex;
  gap: 16px;
}

.sector-col {
  flex: 1;
}

.sector-label {
  font-size: 13px;
  font-weight: bold;
  padding-bottom: 8px;
  margin-bottom: 8px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
}

.sector-label.up { color: #ef5350; }
.sector-label.down { color: #42a5f5; }

.sector-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 5px 0;
  font-size: 13px;
}

.sector-name { color: #ddd; }

.sector-pct {
  font-weight: bold;
  font-family: monospace;
}

.empty-mini {
  text-align: center;
  color: #999;
  padding-top: 20px;
}
</style>
