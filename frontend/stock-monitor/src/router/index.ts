import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/',
      name: 'china-stock',
      component: () => import('../views/ChinaStockView.vue'),
    },
    {
      path: '/hsgt',
      name: 'hsgt',
      component: () => import('../views/HsgtView.vue'),
    },
    {
      path: '/sector-flow',
      name: 'sector-flow',
      component: () => import('../views/SectorFlowView.vue'),
    },
    {
      path: '/ipo-calendar',
      name: 'ipo-calendar',
      component: () => import('../views/IpoCalendarView.vue'),
    },
    {
      path: '/security-news',
      name: 'security-news',
      component: () => import('../views/SecurityNewsView.vue'),
    },
    {
      path: '/dashboard',
      name: 'dashboard',
      component: () => import('../views/Dashboard.vue'),
    },
    {
      path: '/market/:type',
      name: 'market-detail',
      component: () => import('../views/MarketDetailView.vue'),
    },
    {
      path: '/stock/:market/:code',
      name: 'stock-detail',
      component: () => import('../views/StockDetailView.vue'),
    },
  ],
})

export default router
