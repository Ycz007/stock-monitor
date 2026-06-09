<script setup lang="ts">
import { ref, onMounted, onUnmounted, type Ref } from 'vue'
import {
  getSecurityNews,
  getNewsArticle,
  markNewsRead,
  type TSecurityNews,
  type NewsArticle,
  type PageResult,
} from '@/api/index'

const loading = ref(false)
const newsList: Ref<TSecurityNews[]> = ref([])
const wsConnected = ref(false)
const paused = ref(false)
const currentPage = ref(1)
const pageSize = 20
const totalPages = ref(1)
const readIds = ref(new Set<number>())

// ===== 详情弹窗 =====
const detailVisible = ref(false)
const detailLoading = ref(false)
const article: Ref<NewsArticle | null> = ref(null)
const articleError = ref(false)

async function showDetail(item: TSecurityNews) {
  handleRead(item)
  detailVisible.value = true
  detailLoading.value = true
  articleError.value = false
  article.value = null
  try {
    article.value = await getNewsArticle(item.id)
  } catch {
    articleError.value = true
  } finally {
    detailLoading.value = false
  }
}

function closeDetail() {
  detailVisible.value = false
  article.value = null
  articleError.value = false
}

let timer: number | null = null
let ws: WebSocket | null = null
let wsReconnectTimer: number | null = null

// ===== HTTP 拉取 =====
async function fetchData(page = 1) {
  loading.value = true
  try {
    const result: PageResult<TSecurityNews> = await getSecurityNews(page, pageSize)
    newsList.value = result.records
    totalPages.value = result.pages
  } finally {
    loading.value = false
  }
}

function loadMore() {
  if (currentPage.value < totalPages.value) {
    currentPage.value++
    fetchData(currentPage.value).then(() => {
      const container = document.getElementById('news-list-container')
      if (container) container.scrollTop = 0
    })
  }
}

function prevPage() {
  if (currentPage.value > 1) {
    currentPage.value--
    fetchData(currentPage.value)
  }
}

function nextPage() {
  if (currentPage.value < totalPages.value) {
    currentPage.value++
    fetchData(currentPage.value)
  }
}

// ===== WebSocket 连接 =====
function connectWs() {
  if (ws && ws.readyState === WebSocket.OPEN) return
  try {
    const protocol = location.protocol === 'https:' ? 'wss:' : 'ws:'
    ws = new WebSocket(`${protocol}//${location.host}/ws/news`)
    ws.onopen = () => {
      wsConnected.value = true
      const ping = setInterval(() => {
        if (ws?.readyState === WebSocket.OPEN) ws.send('ping')
      }, 30000)
      ws.addEventListener('close', () => clearInterval(ping))
    }
    ws.onmessage = (event) => {
      try {
        const msg = JSON.parse(event.data)
        if (msg.type === 'news' && msg.data) {
          newsList.value.unshift(msg.data)
          if (newsList.value.length > 100) newsList.value.pop()
        }
      } catch {
        /* ignore */
      }
    }
    ws.onclose = () => {
      wsConnected.value = false
      scheduleReconnect()
    }
    ws.onerror = () => {
      ws?.close()
    }
  } catch {
    scheduleReconnect()
  }
}

function scheduleReconnect() {
  if (wsReconnectTimer) clearTimeout(wsReconnectTimer)
  wsReconnectTimer = window.setTimeout(() => connectWs(), 5000)
}

// ===== 定时刷新(兜底) =====
function startTimer() {
  stopTimer()
  timer = window.setInterval(() => {
    if (!paused.value) fetchData(currentPage.value)
  }, 10000)
}
function stopTimer() {
  if (timer !== null) {
    clearInterval(timer)
    timer = null
  }
}

function onMouseEnter() {
  paused.value = true
  stopTimer()
}
function onMouseLeave() {
  paused.value = false
  startTimer()
}

// 标记已读
function handleRead(item: TSecurityNews) {
  if (readIds.value.has(item.id)) return
  readIds.value.add(item.id)
  markNewsRead(item.id).catch(() => {})
}

function formatTime(d: string) {
  if (!d) return ''
  return d.substring(0, 16) || d
}

function formatDateOnly(d: string) {
  if (!d) return ''
  return d.substring(0, 10) || d
}

onMounted(() => {
  fetchData()
  startTimer()
  connectWs()
})

onUnmounted(() => {
  stopTimer()
  if (wsReconnectTimer) clearTimeout(wsReconnectTimer)
  if (ws) {
    ws.close()
    ws = null
  }
})
</script>

<template>
  <div class="page-container" @mouseenter="onMouseEnter" @mouseleave="onMouseLeave">
    <div class="page-header">
      <h2 class="page-title">证券快讯</h2>
      <span class="page-desc">实时滚动资讯，沪深两市要闻速递</span>
      <span
        class="ws-status"
        :class="{ connected: wsConnected }"
        :title="wsConnected ? 'WebSocket已连接(实时推送)' : 'WebSocket未连接(定时轮询)'"
      >
        ● {{ wsConnected ? '实时推送' : '定时轮询' }}
      </span>
    </div>

    <div class="content-layout" v-loading="loading">
      <!-- 快讯列表 -->
      <div id="news-list-container" class="news-list">
        <div v-if="newsList.length === 0" class="empty-tip">暂无快讯数据</div>
        <TransitionGroup name="news-fade" tag="div">
          <div
            v-for="item in newsList"
            :key="item.id"
            class="news-item"
            :class="{ 'is-read': readIds.has(item.id) }"
            @click="showDetail(item)"
          >
            <div class="news-meta">
              <span class="news-tag" :class="item.newsType">
                {{ item.newsType === 'tip' ? '快讯' : item.newsType === 'announcement' ? '公告' : '新闻' }}
              </span>
              <span class="news-source">{{ item.source || '本站' }}</span>
              <span class="news-date">{{ formatDateOnly(item.createTime) }}</span>
            </div>
            <div class="news-title">{{ item.title }}</div>
            <div class="news-footer">
              <span class="news-time">{{ formatTime(item.createTime) }}</span>
              <span v-if="item.stockName" class="news-stock">{{ item.stockName }}</span>
              <span v-if="item.stockCode" class="news-code">{{ item.stockCode }}</span>
            </div>
          </div>
        </TransitionGroup>
      </div>

      <!-- 侧边栏：统计 + 筛选 -->
      <div class="side-panel">
        <div class="side-card">
          <div class="side-title">📊 快讯统计</div>
          <div class="stat-item">
            <span class="stat-label">当前显示</span>
            <span class="stat-value">{{ newsList.length }} 条</span>
          </div>
          <div class="stat-item">
            <span class="stat-label">当前页</span>
            <span class="stat-value">{{ currentPage }} / {{ totalPages }}</span>
          </div>
          <div class="stat-item">
            <span class="stat-label">已读数</span>
            <span class="stat-value">{{ readIds.size }} 条</span>
          </div>
          <div class="stat-item">
            <span class="stat-label">连接状态</span>
            <span class="stat-value" :class="{ 'ws-on': wsConnected }">
              {{ wsConnected ? '🟢 实时' : '🟡 轮询' }}
            </span>
          </div>
        </div>

        <div class="side-card">
          <div class="side-title">📰 快讯类型</div>
          <div class="type-tags">
            <span class="type-tag tag-tip">快讯</span>
            <span class="type-tag tag-news">新闻</span>
            <span class="type-tag tag-announce">公告</span>
          </div>
        </div>

        <!-- 翻页 -->
        <div class="side-card">
          <div class="side-title">📄 翻页导航</div>
          <div class="page-btns">
            <button class="nav-btn" :disabled="currentPage <= 1" @click="prevPage">
              ← 上一页
            </button>
            <button class="nav-btn" :disabled="currentPage >= totalPages" @click="nextPage">
              下一页 →
            </button>
          </div>
        </div>
      </div>
    </div>

    <!-- 详情弹窗: 全文阅读 -->
    <Teleport to="body">
      <div v-if="detailVisible" class="detail-overlay" @click.self="closeDetail">
        <div class="detail-dialog">
          <!-- 加载中 -->
          <div v-if="detailLoading" class="detail-loading">
            <span class="loading-spinner"></span>
            <span>正在加载文章...</span>
          </div>

          <!-- 加载失败 -->
          <div v-else-if="articleError" class="detail-error">
            <span class="error-icon">⚠️</span>
            <p>文章加载失败</p>
            <button class="retry-btn" @click="closeDetail">关闭</button>
          </div>

          <!-- 文章内容 -->
          <template v-else-if="article">
            <div class="article-scroll">
              <div class="article-header-block">
                <h1 class="article-title">{{ article.title }}</h1>
                <div class="article-meta-bar">
                  <span class="article-source">{{ article.source }}</span>
                  <span class="article-date" v-if="article.date">{{ article.date }}</span>
                </div>
              </div>
              <div class="article-body-block">
                <template v-for="(block, i) in article.contentBlocks" :key="i">
                  <p v-if="block.type === 'text'" class="article-paragraph">{{ block.content }}</p>
                  <div v-else-if="block.type === 'image'" class="article-image-wrap">
                    <img :src="block.url" class="article-image" loading="lazy" alt="文章配图" />
                  </div>
                </template>
              </div>
            </div>
            <div class="article-bottom-bar">
              <button class="article-close-btn" @click="closeDetail">关闭</button>
              <span class="article-chars">{{ article.totalChars }} 字</span>
            </div>
          </template>
        </div>
      </div>
    </Teleport>
  </div>
</template>

<style scoped>
.page-container {
  padding: 20px;
  max-width: 1400px;
  margin: 0 auto;
}

.page-header {
  margin-bottom: 20px;
  display: flex;
  align-items: center;
  gap: 12px;
}

.page-title {
  font-size: 20px;
  font-weight: 700;
  color: #1a1a1a;
}

.page-desc {
  font-size: 13px;
  color: #999;
  flex: 1;
}

.ws-status {
  font-size: 12px;
  color: #999;
}

.ws-status.connected {
  color: #52c41a;
}

/* 内容布局 */
.content-layout {
  display: grid;
  grid-template-columns: 1fr 280px;
  gap: 16px;
  align-items: start;
}

/* 快讯列表 */
.news-list {
  background: #fff;
  border: 1px solid #e8e8e8;
  border-radius: 6px;
  max-height: 75vh;
  overflow-y: auto;
}

.news-item {
  padding: 14px 16px;
  border-bottom: 1px solid #f0f0f0;
  cursor: pointer;
  transition: background 0.2s;
  border-left: 3px solid transparent;
}

.news-item:hover {
  background: #fafafa;
  border-left-color: #c8102e;
}

.news-item.is-read {
  opacity: 0.6;
}

.news-item.is-read .news-title {
  color: #999;
}

.news-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}

.news-tag {
  display: inline-block;
  padding: 2px 8px;
  border-radius: 3px;
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 1px;
}

.news-tag.tip {
  background: #fff0f0;
  color: #e33b3b;
}

.news-tag.news, .news-tag.announcement {
  background: #f0f5ff;
  color: #2b6de9;
}

.news-source {
  font-size: 11px;
  color: #bbb;
}

.news-date {
  font-size: 11px;
  color: #bbb;
  margin-left: auto;
}

.news-title {
  font-size: 14px;
  color: #333;
  line-height: 1.6;
  margin-bottom: 6px;
}

.news-footer {
  display: flex;
  align-items: center;
  gap: 10px;
}

.news-time {
  font-size: 11px;
  color: #ccc;
}

.news-stock {
  font-size: 11px;
  color: #2b6de9;
  background: #f0f5ff;
  padding: 1px 6px;
  border-radius: 2px;
}

.news-code {
  font-size: 11px;
  color: #999;
}

.empty-tip {
  text-align: center;
  color: #bbb;
  padding: 80px 0;
}

/* 新消息插入动画 */
.news-fade-enter-active {
  transition: all 0.4s ease;
}

.news-fade-enter-from {
  opacity: 0;
  transform: translateY(-10px);
}

/* 侧边栏 */
.side-panel {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.side-card {
  background: #fff;
  border: 1px solid #e8e8e8;
  border-radius: 6px;
  padding: 16px;
}

.side-title {
  font-size: 14px;
  font-weight: 600;
  color: #333;
  margin-bottom: 12px;
  padding-bottom: 8px;
  border-bottom: 1px solid #eee;
}

.stat-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 6px 0;
  font-size: 13px;
}

.stat-label {
  color: #999;
}

.stat-value {
  color: #333;
  font-weight: 600;
}

.stat-value.ws-on {
  color: #52c41a;
}

.type-tags {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.type-tag {
  padding: 4px 12px;
  border-radius: 4px;
  font-size: 12px;
  font-weight: 600;
}

.tag-tip {
  background: #fff0f0;
  color: #e33b3b;
}

.tag-news {
  background: #f0f5ff;
  color: #2b6de9;
}

.tag-announce {
  background: #fffbe6;
  color: #d46b08;
}

.page-btns {
  display: flex;
  gap: 8px;
}

.nav-btn {
  flex: 1;
  padding: 8px 12px;
  border: 1px solid #d9d9d9;
  background: #fff;
  border-radius: 4px;
  cursor: pointer;
  font-size: 12px;
  color: #333;
  transition: all 0.2s;
}

.nav-btn:hover:not(:disabled) {
  color: #c8102e;
  border-color: #c8102e;
}

.nav-btn:disabled {
  color: #ccc;
  cursor: not-allowed;
}

@media (max-width: 900px) {
  .content-layout {
    grid-template-columns: 1fr;
  }
}

/* ===== 详情弹窗: 文章阅读器 ===== */
.detail-overlay {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.55);
  z-index: 2000;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
}

.detail-dialog {
  background: #fff;
  border-radius: 10px;
  width: 100%;
  max-width: 820px;
  height: 88vh;
  display: flex;
  flex-direction: column;
  box-shadow: 0 16px 60px rgba(0, 0, 0, 0.22);
  animation: dialog-in 0.25s ease;
}

@keyframes dialog-in {
  from { opacity: 0; transform: scale(0.97) translateY(-8px); }
  to   { opacity: 1; transform: scale(1) translateY(0); }
}

/* 加载 / 错误 */
.detail-loading, .detail-error {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 16px;
  flex: 1;
  color: #999;
  font-size: 15px;
}

.loading-spinner {
  width: 36px; height: 36px;
  border: 3px solid #eee;
  border-top-color: #c8102e;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}

@keyframes spin { to { transform: rotate(360deg); } }

.error-icon { font-size: 40px; }

.retry-btn {
  padding: 8px 24px;
  border: 1px solid #d9d9d9;
  background: #fff;
  border-radius: 6px;
  cursor: pointer;
  font-size: 14px;
}

.retry-btn:hover { border-color: #c8102e; color: #c8102e; }

/* 文章滚动区 */
.article-scroll {
  flex: 1;
  overflow-y: auto;
  padding: 0;
}

/* 标题区 */
.article-header-block {
  padding: 32px 36px 20px;
  border-bottom: 1px solid #f0f0f0;
}

.article-title {
  font-size: 22px;
  font-weight: 700;
  color: #1a1a1a;
  line-height: 1.5;
  margin: 0 0 16px;
}

.article-meta-bar {
  display: flex;
  align-items: center;
  gap: 16px;
  font-size: 14px;
  color: #999;
}

.article-source {
  color: #c8102e;
  font-weight: 600;
}

.article-date {
  color: #aaa;
}

/* 正文区 */
.article-body-block {
  padding: 28px 36px 40px;
}

.article-paragraph {
  font-size: 16px;
  line-height: 2;
  color: #333;
  margin: 0 0 20px;
  text-indent: 2em;
  letter-spacing: 0.02em;
}

.article-paragraph:last-child { margin-bottom: 0; }

.article-image-wrap {
  margin: 16px 0 24px;
  text-align: center;
}

.article-image {
  max-width: 100%;
  height: auto;
  border-radius: 4px;
  border: 1px solid #eee;
}

/* 底部工具栏 */
.article-bottom-bar {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 20px;
  padding: 16px 36px;
  border-top: 1px solid #f0f0f0;
  background: #fafafa;
}

.article-close-btn {
  padding: 8px 32px;
  border: 1px solid #d9d9d9;
  background: #fff;
  border-radius: 6px;
  cursor: pointer;
  font-size: 14px;
  color: #666;
  transition: all 0.2s;
}

.article-close-btn:hover {
  background: #c8102e;
  color: #fff;
  border-color: #c8102e;
}

.article-chars {
  font-size: 12px;
  color: #bbb;
}
</style>
