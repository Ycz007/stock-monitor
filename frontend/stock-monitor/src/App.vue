<script setup lang="ts">
import { ref, onUnmounted } from 'vue'
import { RouterView, useRoute } from 'vue-router'

const route = useRoute()
const refreshing = ref(false)

const tabs = [
  { path: '/', label: '中国指数' },
  { path: '/hsgt', label: '港股通动向' },
  { path: '/sector-flow', label: '板块资金流' },
  { path: '/ipo-calendar', label: '新股上市日历' },
  { path: '/security-news', label: '证券快讯' },
]

// 实时时钟
const now = ref(new Date())
const clockTimer = window.setInterval(() => { now.value = new Date() }, 1000)
onUnmounted(() => clearInterval(clockTimer))

// 刷新
const viewKey = ref(0)
function doRefresh() {
  if (refreshing.value) return
  refreshing.value = true
  viewKey.value++
  setTimeout(() => { refreshing.value = false }, 600)
}
</script>

<template>
  <div id="app-container">
    <header class="app-header">
      <div class="header-left">
        <span class="header-logo">📊</span>
        <span class="header-title">证券行情数据系统</span>
      </div>
      <div class="header-center">
        <nav class="header-tabs">
          <router-link
            v-for="tab in tabs"
            :key="tab.path"
            :to="tab.path"
            class="tab-item"
            :class="{ active: route.path === tab.path }"
          >
            {{ tab.label }}
          </router-link>
        </nav>
      </div>
      <div class="header-right">
        <span class="header-clock">{{ now.toLocaleTimeString('zh-CN', { hour12: false }) }}</span>
      </div>
    </header>

    <main class="app-main">
      <RouterView :key="viewKey" />
    </main>

  </div>
</template>

<style>
/* ===== 全局重置 ===== */
* {
  margin: 0;
  padding: 0;
  box-sizing: border-box;
}

html, body, #app {
  height: 100%;
  font-family: 'Microsoft YaHei', 'PingFang SC', 'Helvetica Neue', sans-serif;
  background: #f5f6fa;
  color: #333;
  overflow-x: hidden;
}

/* ===== 顶部标题栏 ===== */
.app-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 48px;
  padding: 0 20px;
  background: #c8102e;
  flex-shrink: 0;
  z-index: 100;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 8px;
}

.header-logo {
  font-size: 20px;
}

.header-title {
  font-size: 16px;
  font-weight: 700;
  color: #fff;
  letter-spacing: 2px;
}

.header-center {
  display: flex;
  align-items: center;
}

.header-tabs {
  display: flex;
  gap: 0;
}

.tab-item {
  display: inline-flex;
  align-items: center;
  padding: 0 18px;
  height: 48px;
  color: rgba(255,255,255,0.75);
  text-decoration: none;
  font-size: 14px;
  font-weight: 500;
  letter-spacing: 1px;
  transition: all 0.2s;
  border-bottom: 3px solid transparent;
}

.tab-item:hover {
  color: #fff;
  background: rgba(255,255,255,0.08);
}

.tab-item.active {
  color: #fff;
  border-bottom-color: #ffd700;
  background: rgba(0,0,0,0.1);
}

.header-right {
  display: flex;
  align-items: center;
  gap: 10px;
}

.header-clock {
  color: rgba(255,255,255,0.85);
  font-size: 13px;
  font-family: 'Consolas', 'Monaco', monospace;
  letter-spacing: 1px;
}

/* 刷新按钮 */
.refresh-btn {
  width: 26px;
  height: 26px;
  padding: 0;
  border: none;
  background: transparent;
  cursor: pointer;
  color: rgba(255,255,255,0.65);
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  transition: all 0.15s;
}

.refresh-btn:hover { color: #fff; background: rgba(255,255,255,0.12); }
.refresh-btn.spinning svg { animation: spin 0.5s ease-in-out; pointer-events: none; }

@keyframes spin {
  from { transform: rotate(0deg); }
  to { transform: rotate(360deg); }
}

/* ===== 内容区 ===== */
.app-main {
  flex: 1;
  overflow-y: auto;
  background: #f5f6fa;
}

/* ===== 滚动条 ===== */
::-webkit-scrollbar {
  width: 5px;
  height: 5px;
}
::-webkit-scrollbar-thumb {
  background: rgba(0,0,0,0.15);
  border-radius: 3px;
}
::-webkit-scrollbar-track {
  background: transparent;
}
</style>
