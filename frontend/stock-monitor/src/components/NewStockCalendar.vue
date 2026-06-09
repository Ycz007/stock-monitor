<script setup lang="ts">
import { ref, computed, watch, onMounted, onUnmounted, type Ref } from 'vue'
import { getNewStock, type TNewStock, type PageResult } from '@/api/index'

const loading = ref(false)
const pageResult: Ref<PageResult<TNewStock> | null> = ref(null)
const currentPage = ref(1)
const pageSize = 20
const paused = ref(false)
let timer: number | null = null

const totalPages = computed(() => pageResult.value?.pages ?? 1)

async function fetchData() {
  loading.value = true
  try {
    pageResult.value = await getNewStock(currentPage.value, pageSize)
  } finally {
    loading.value = false
  }
}

function startPageTimer() {
  stopPageTimer()
  timer = window.setInterval(() => {
    if (!paused.value && totalPages.value > 1) {
      currentPage.value = currentPage.value >= totalPages.value ? 1 : currentPage.value + 1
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
  return d ? d : '--'
}

onMounted(() => { fetchData(); startPageTimer() })
onUnmounted(() => stopPageTimer())
</script>

<template>
  <div class="card" @mouseenter="onMouseEnter" @mouseleave="onMouseLeave">
    <div class="card-header">
      <span class="card-title">新股上市日历</span>
    </div>
    <div class="card-body" v-loading="loading" style="overflow-y:auto">
      <el-table :data="pageResult?.records ?? []" stripe size="small" style="width:100%">
        <el-table-column prop="stockName" label="证券简称" min-width="80" />
        <el-table-column prop="stockCode" label="代码" width="90" />
        <el-table-column label="上市日期" width="110">
          <template #default="{ row }">{{ formatDate(row.listingDate) }}</template>
        </el-table-column>
        <el-table-column label="行业" min-width="70">
          <template #default="{ row }">{{ row.industry || '--' }}</template>
        </el-table-column>
        <el-table-column label="市场" width="60">
          <template #default="{ row }">
            <el-tag :type="row.market === 'SH' ? 'danger' : 'primary'" size="small">
              {{ row.market === 'SH' ? '沪' : row.market === 'BJ' ? '京' : '深' }}
            </el-tag>
          </template>
        </el-table-column>
      </el-table>
    </div>
    <div v-if="totalPages > 1" class="pager">
      <el-button size="small" :disabled="currentPage <= 1" @click="currentPage--">上一页</el-button>
      <span>{{ currentPage }} / {{ totalPages }}</span>
      <el-button size="small" :disabled="currentPage >= totalPages" @click="currentPage++">下一页</el-button>
    </div>
  </div>
</template>

<style scoped>
.pager {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  padding-top: 8px;
  flex-shrink: 0;
}
.pager span {
  color: #9aa0b4;
  font-size: 13px;
  min-width: 55px;
  text-align: center;
}
</style>
