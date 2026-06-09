<script setup lang="ts">
import ChinaIndex from '@/components/ChinaIndex.vue'
import NewStockCalendar from '@/components/NewStockCalendar.vue'
import SecurityNews from '@/components/SecurityNews.vue'
import HsgtTrend from '@/components/HsgtTrend.vue'
import SectorFlow from '@/components/SectorFlow.vue'
</script>

<template>
  <div class="dashboard">
    <!-- 第一行: 中国指数 (2/3) + 港股通 (1/3) -->
    <div class="row row-top">
      <div class="col col-2-3">
        <ChinaIndex />
      </div>
      <div class="col col-1-3">
        <HsgtTrend />
      </div>
    </div>

    <!-- 第二行: 板块资金流 (1/2) + 新股日历 (1/2) -->
    <div class="row row-mid">
      <div class="col col-1-2">
        <SectorFlow />
      </div>
      <div class="col col-1-2">
        <NewStockCalendar />
      </div>
    </div>

    <!-- 第三行: 证券快讯 (全宽) -->
    <div class="row row-bottom">
      <div class="col col-full">
        <SecurityNews />
      </div>
    </div>
  </div>
</template>

<style scoped>
/* ===== 暗色大屏主题变量 ===== */
.dashboard {
  --bg-primary: #0c0f1c;
  --bg-card: #151828;
  --bg-card-hover: #1a1e32;
  --text-primary: #e0e0e0;
  --text-secondary: #9aa0b4;
  --border-card: rgba(255, 255, 255, 0.06);
  --color-up: #ef5350;
  --color-down: #42a5f5;
  --header-height: 52px;

  background: var(--bg-primary);
  color: var(--text-primary);
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 16px 20px;
  min-height: 100%;
}

.row {
  display: flex;
  gap: 16px;
}

.col { flex: 1; }

.col-2-3 { flex: 2; }
.col-1-3 { flex: 1; }
.col-1-2 { flex: 1; }
.col-full { flex: 1; width: 100%; }

/* 卡片样式 */
:deep(.card) {
  background: var(--bg-card);
  border: 1px solid var(--border-card);
  border-radius: 6px;
  padding: 14px 16px;
  transition: background 0.3s;
  height: 100%;
  display: flex;
  flex-direction: column;
}

:deep(.card:hover) {
  background: var(--bg-card-hover);
}

:deep(.card-header) {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 10px;
  margin-bottom: 10px;
  border-bottom: 1px solid var(--border-card);
}

:deep(.card-title) {
  font-size: 15px;
  font-weight: 700;
  color: #fff;
  letter-spacing: 1px;
  position: relative;
  padding-left: 12px;
}

:deep(.card-title::before) {
  content: '';
  position: absolute;
  left: 0;
  top: 3px;
  bottom: 3px;
  width: 3px;
  background: #409eff;
  border-radius: 2px;
}

:deep(.card-body) {
  flex: 1;
  overflow: hidden;
}

:deep(.page-info) {
  color: var(--text-secondary);
  font-size: 12px;
}

/* Element Plus 表格暗色 */
:deep(.el-table) {
  --el-table-bg-color: transparent;
  --el-table-tr-bg-color: transparent;
  --el-table-header-bg-color: rgba(255, 255, 255, 0.04);
  --el-table-border-color: rgba(255, 255, 255, 0.06);
  --el-table-text-color: #ddd;
  --el-table-header-text-color: #aaa;
  --el-table-row-hover-bg-color: rgba(255, 255, 255, 0.05);
  font-size: 12px;
}

:deep(.el-table th.el-table__cell) {
  background: rgba(255, 255, 255, 0.04);
  font-weight: 600;
  font-size: 12px;
}

:deep(.el-table--striped .el-table__body tr.el-table__row--striped td.el-table__cell) {
  background: rgba(255, 255, 255, 0.02);
}

:deep(.el-loading-mask) {
  background-color: rgba(21, 24, 40, 0.7);
}

/* 响应式 */
@media (max-width: 1200px) {
  .row {
    flex-direction: column;
  }
  .col-2-3, .col-1-3, .col-1-2 { flex: 1; }
}

@media (max-width: 768px) {
  :deep(.card) { padding: 10px; }
  :deep(.card-title) { font-size: 13px; }
}
</style>
