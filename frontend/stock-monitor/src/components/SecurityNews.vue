<script setup lang="ts">
import { ref, onMounted, onUnmounted, type Ref } from 'vue'
import { getSecurityNews, getNewsArticle, type TSecurityNews, type NewsArticle, type PageResult } from '@/api/index'

const loading = ref(false)
const newsList: Ref<TSecurityNews[]> = ref([])
const wsConnected = ref(false)
const paused = ref(false)
let timer: number | null = null
let ws: WebSocket | null = null
let wsReconnectTimer: number | null = null

// ===== 详情弹窗 =====
const detailVisible = ref(false)
const detailLoading = ref(false)
const article: Ref<NewsArticle | null> = ref(null)
const articleError = ref(false)

async function showDetail(item: TSecurityNews) {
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

// ===== HTTP 拉取 =====
async function fetchData() {
  loading.value = true
  try {
    const result: PageResult<TSecurityNews> = await getSecurityNews(1, 20)
    newsList.value = result.records
  } finally {
    loading.value = false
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
      // 心跳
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
          if (newsList.value.length > 50) newsList.value.pop()
        }
      } catch { /* ignore */ }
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
    if (!paused.value) fetchData()
  }, 10000)
}
function stopTimer() {
  if (timer !== null) { clearInterval(timer); timer = null }
}

function onMouseEnter() { paused.value = true; stopTimer() }
function onMouseLeave() { paused.value = false; startTimer(); fetchData() }

function formatTime(d: string) {
  if (!d) return ''
  return d.substring(11, 16) || d
}

onMounted(() => {
  fetchData()
  startTimer()
  connectWs()
})
onUnmounted(() => {
  stopTimer()
  if (wsReconnectTimer) clearTimeout(wsReconnectTimer)
  if (ws) { ws.close(); ws = null }
})
</script>

<template>
  <div class="card news-card" @mouseenter="onMouseEnter" @mouseleave="onMouseLeave">
    <div class="card-header">
      <span class="card-title">证券快讯</span>
      <span
        class="ws-status"
        :class="{ connected: wsConnected }"
        :title="wsConnected ? 'WebSocket已连接(实时)' : 'WebSocket未连接(轮询)'"
      >● {{ wsConnected ? '实时' : '轮询' }}</span>
    </div>
    <div class="card-body news-body" v-loading="loading">
      <div v-if="newsList.length === 0" class="empty-tip">暂无快讯</div>
      <TransitionGroup name="news-fade" tag="div">
        <div
          v-for="item in newsList"
          :key="item.id"
          class="news-item"
          @click="showDetail(item)"
        >
          <span class="news-icon" :class="item.newsType">
            {{ item.newsType === 'tip' ? '💡' : '📰' }}
          </span>
          <span class="news-title">{{ item.title }}</span>
          <span class="news-time">{{ formatTime(item.createTime) }}</span>
        </div>
      </TransitionGroup>
    </div>

    <!-- 详情弹窗: 全文阅读 -->
    <Teleport to="body">
      <div v-if="detailVisible" class="detail-overlay" @click.self="closeDetail">
        <div class="detail-dialog">
          <div v-if="detailLoading" class="detail-loading">
            <span class="loading-spinner"></span>
            <span>正在加载文章...</span>
          </div>
          <div v-else-if="articleError" class="detail-error">
            <span class="error-icon">⚠️</span>
            <p>文章加载失败</p>
            <button class="retry-btn" @click="closeDetail">关闭</button>
          </div>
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
.news-card { grid-column: 1 / -1; }
.news-body { max-height: 220px; overflow-y: auto; }

.news-item {
  display: flex;
  align-items: center;
  padding: 6px 0;
  border-bottom: 1px solid rgba(255, 255, 255, 0.05);
  font-size: 13px;
  cursor: pointer;
  transition: opacity 0.15s;
}
.news-item:hover { opacity: 0.8; }
.news-icon { flex-shrink: 0; margin-right: 8px; font-size: 14px; }
.news-title {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  margin-right: 12px;
}
.news-time { flex-shrink: 0; color: #999; font-size: 12px; }

.ws-status { font-size: 11px; margin-left: 8px; color: #909399; }
.ws-status.connected { color: #67c23a; }

.empty-tip { text-align: center; color: #999; padding: 40px 0; }

/* 新消息插入动画 */
.news-fade-enter-active { transition: all 0.4s ease; }
.news-fade-enter-from { opacity: 0; transform: translateY(-10px); }
</style>

<!-- 弹窗样式(非 scoped: Teleport 到 body) -->
<style>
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
.detail-loading, .detail-error {
  display: flex; flex-direction: column; align-items: center;
  justify-content: center; gap: 16px; flex: 1; color: #999; font-size: 15px;
}
.loading-spinner {
  width: 36px; height: 36px;
  border: 3px solid #eee; border-top-color: #c8102e;
  border-radius: 50%; animation: spin 0.8s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }
.error-icon { font-size: 40px; }
.retry-btn {
  padding: 8px 24px; border: 1px solid #d9d9d9;
  background: #fff; border-radius: 6px; cursor: pointer; font-size: 14px;
}
.retry-btn:hover { border-color: #c8102e; color: #c8102e; }
.article-scroll { flex: 1; overflow-y: auto; padding: 0; }
.article-header-block { padding: 32px 36px 20px; border-bottom: 1px solid #f0f0f0; }
.article-title { font-size: 22px; font-weight: 700; color: #1a1a1a; line-height: 1.5; margin: 0 0 16px; }
.article-meta-bar { display: flex; align-items: center; gap: 16px; font-size: 14px; color: #999; }
.article-source { color: #c8102e; font-weight: 600; }
.article-date { color: #aaa; }
.article-body-block { padding: 28px 36px 40px; }
.article-paragraph {
  font-size: 16px; line-height: 2; color: #333; margin: 0 0 20px;
  text-indent: 2em; letter-spacing: 0.02em;
}
.article-paragraph:last-child { margin-bottom: 0; }
.article-bottom-bar {
  display: flex; align-items: center; justify-content: center; gap: 20px;
  padding: 16px 36px; border-top: 1px solid #f0f0f0; background: #fafafa;
}
.article-close-btn {
  padding: 8px 32px; border: 1px solid #d9d9d9; background: #fff;
  border-radius: 6px; cursor: pointer; font-size: 14px; color: #666; transition: all 0.2s;
}
.article-close-btn:hover { background: #c8102e; color: #fff; border-color: #c8102e; }
.article-chars { font-size: 12px; color: #bbb; }
</style>
