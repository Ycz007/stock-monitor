import request from '@/utils/request'

export interface PageResult<T> {
  total: number
  pages: number
  current: number
  size: number
  records: T[]
}

// ==================== 新股日历 ====================
export interface TNewStock {
  id: number
  stockCode: string
  stockName: string
  ipoDate: string
  listingDate: string
  issuePrice: number
  issuePe: number
  industry: string
  market: string
  status: number
}

export function getNewStock(page = 1, size = 10, force = false) {
  return request.get<unknown, PageResult<TNewStock>>('/calendar/newstock', {
    params: { page, size, force },
  })
}

// ==================== 证券快讯 ====================
export interface TSecurityNews {
  id: number
  title: string
  content: string | null
  source: string
  newsDate: string
  newsType: string
  stockCode: string | null
  stockName: string | null
  url: string | null
  createTime: string
}

export function getSecurityNews(page = 1, size = 10) {
  return request.get<unknown, PageResult<TSecurityNews>>('/news/express', {
    params: { page, size },
  })
}

export function markNewsRead(id: number) {
  return request.post(`/news/read/${id}`)
}

/** 获取单条快讯详情（含完整内容） */
export function getNewsDetail(id: number) {
  return request.get<unknown, TSecurityNews>(`/news/${id}`)
}

export interface ContentBlock {
  type: 'text' | 'image'
  content?: string   // text block
  url?: string       // image block
}

/** 抓取新闻原文全文 */
export interface NewsArticle {
  title: string
  source: string
  date: string | null
  contentBlocks: ContentBlock[]
  totalChars: number
  totalImages: number
}

export function getNewsArticle(id: number) {
  return request.get<unknown, NewsArticle>(`/news/${id}/article`)
}

// ==================== 港股通 ====================
export interface THsgtTrend {
  id: number
  tradeDate: string
  direction: string
  market: string
  netInflow: number
  balance: number
}

export function getHsgtDetail(force = false) {
  return request.get<unknown, THsgtTrend[]>('/hsgt/detail', {
    params: { force },
  })
}

export interface HsgtHistoryPoint {
  date: string
  tradeDate: string
  northNet: number  // 北向净流入
  southNet: number  // 南向净流入
  balance: number   // 成交总额
}

export function getHsgtHistory(days = 30, force = false) {
  return request.get<unknown, HsgtHistoryPoint[]>('/hsgt/history', {
    params: { days, force },
  })
}

// ==================== 板块资金流 ====================
export interface TSectorFlow {
  id: number
  sectorCode: string
  sectorName: string
  tradeDate: string
  mainNetInflow: number
  superLargeNetInflow: number
  largeNetInflow: number
  mediumNetInflow: number
  smallNetInflow: number
  changePercent: number
}

export interface SectorFlowData {
  topUp: TSectorFlow[]
  topDown: TSectorFlow[]
}

export function getSectorFlow(force = false) {
  return request.get<unknown, SectorFlowData>('/sector/flow', {
    params: { force },
  })
}

/** 获取全部板块资金流明细（用于完整表格） */
export function getSectorFlowAll(force = false) {
  return request.get<unknown, TSectorFlow[]>('/sector/all', {
    params: { force },
  })
}

// ==================== 股票/指数行情 ====================
export interface TStockQuote {
  id: number
  stockCode: string
  stockName: string
  tradeDate: string
  latestPrice: number
  changeAmount: number
  changePercent: number
  openPrice: number
  highPrice: number
  lowPrice: number
  prevClose: number
  volume: number
  amount: number
  turnoverRate: number | null
  amplitude: number | null
  market: string
  source: string
}

/** 查询指定市场的行情列表 */
export function getStockQuoteList(market?: string, force = false) {
  return request.get<unknown, TStockQuote[]>('/stock/quote/list', {
    params: { ...(market ? { market } : {}), force },
  })
}

/** 查询单个股票/指数最新行情 */
export function getStockQuoteByCode(code: string) {
  return request.get<unknown, TStockQuote>(`/stock/quote/${code}`)
}

/** K线数据点 */
export interface KlinePoint {
  date: string
  tradeDate: string
  open: number
  close: number
  high: number
  low: number
  volume: number
  pct: number
}

/** 查询K线历史数据 */
export function getStockKline(code: string, days = 30) {
  return request.get<unknown, KlinePoint[]>(`/stock/quote/${code}/kline`, {
    params: { days },
  })
}
