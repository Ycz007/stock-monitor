/**
 * Mock K线数据生成器
 * - 30日日K线数据
 * - 当天分时数据（240点/分钟级）
 */

export interface KlineDay {
  date: string
  open: number
  close: number
  high: number
  low: number
  volume: number
  pct: number
}

export interface MinutePoint {
  time: string   // "09:30"
  price: number
  volume: number
}

/* ====================== 伪随机数 ====================== */
function seededRandom(seed: number) {
  let s = seed | 0
  return function () {
    s = (s + 0x6d2b79f5) | 0
    let t = Math.imul(s ^ (s >>> 15), 1 | s)
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296
  }
}

/* ====================== 交易日列表 ====================== */
function tradingDates(days: number): string[] {
  const dates: string[] = []
  const now = new Date()
  const cursor = new Date(now)
  let collected = 0
  for (let i = 0; i < days * 2 + 10 && collected <= days; i++) {
    const dow = cursor.getDay()
    if (dow !== 0 && dow !== 6) {
      dates.unshift(`${cursor.getMonth() + 1}/${cursor.getDate()}`)
      collected++
    }
    cursor.setDate(cursor.getDate() - 1)
  }
  return dates
}

/* ====================== 30日日K生成 ====================== */
export function generateMockKline(
  basePrice: number,
  netPct: number,
  seed?: number,
): KlineDay[] {
  const days = 30
  const dates = tradingDates(days)
  const rng = seededRandom(seed ?? Math.round(basePrice * 100))

  const trendPerDay = netPct / days
  const volatility = 0.8 + rng() * 0.6
  const gapChance = 0.15

  const result: KlineDay[] = []
  const startPrice = basePrice / (1 + netPct / 100)
  let prevClose = startPrice * (1 + (rng() - 0.5) * 0.01)

  for (let i = 0; i < days; i++) {
    const shock = (rng() - 0.5) * 2 * volatility
    const ret = trendPerDay + shock
    const gap = rng() < gapChance ? (rng() - 0.5) * volatility * 0.6 : 0
    const open = prevClose * (1 + gap / 100)
    const close = open * (1 + ret / 100)
    const high = Math.max(open, close) * (1 + rng() * volatility * 0.4 / 100)
    const low = Math.min(open, close) * (1 - rng() * volatility * 0.4 / 100)

    const baseVol = 20 + rng() * 50
    const volMultiplier = 1 + (Math.abs(ret) / volatility) * 3
    const volume = +(baseVol * volMultiplier).toFixed(1)

    const pct = +(((close - startPrice) / startPrice) * 100).toFixed(2)

    result.push({
      date: dates[i],
      open: +open.toFixed(2),
      close: +close.toFixed(2),
      high: +high.toFixed(2),
      low: +low.toFixed(2),
      volume,
      pct,
    })

    prevClose = close
  }
  return result
}

/* ====================== 当天分时生成（每分钟一个点） ====================== */
export function generateIntraday(
  basePrice: number,
  dayPct: number,
  seed?: number,
): MinutePoint[] {
  const rng = seededRandom(seed ?? Math.round(basePrice * 137))

  // 9:30 - 11:30  共 121 分钟 (含9:30)
  // 13:00 - 15:00 共 121 分钟 (含13:00)
  const points: MinutePoint[] = []

  const openPrice = basePrice / (1 + dayPct / 100)
  let price = openPrice

  function genMinVol(shock: number, boost: number): number {
    // 每笔成交量 50~800，波动越大成交越大
    return (40 + rng() * 200 + Math.abs(shock) * boost * 300)
  }

  // 上午时段 9:30-11:30
  const morningMinutes = 121
  for (let m = 0; m < morningMinutes; m++) {
    const hour = 9 + Math.floor((30 + m) / 60)
    const min = (30 + m) % 60
    const time = `${String(hour).padStart(2, '0')}:${String(min).padStart(2, '0')}`

    const morningBoost = m < 30 ? 2.0 : 1.0
    const lunchLull = m > 100 ? 0.4 : 1.0
    const tick = (rng() - 0.48) * 0.08 * morningBoost * lunchLull
    price += price * tick / 100

    points.push({
      time,
      price: +price.toFixed(2),
      volume: +genMinVol(tick, morningBoost * lunchLull).toFixed(1),
    })
  }

  // 午休跳空
  price += price * (rng() - 0.5) * 0.15 / 100

  // 下午时段 13:00-15:00
  const afternoonMinutes = 121
  for (let m = 0; m < afternoonMinutes; m++) {
    const hour = 13 + Math.floor(m / 60)
    const min = m % 60
    const time = `${String(hour).padStart(2, '0')}:${String(min).padStart(2, '0')}`

    const closingPush = m > 100 ? 2.0 : 1.0
    const tick = (rng() - 0.48) * 0.08 * closingPush
    price += price * tick / 100

    points.push({
      time,
      price: +price.toFixed(2),
      volume: +genMinVol(tick, closingPush).toFixed(1),
    })
  }

  // 确保最终价接近目标价
  const lastPrice = points[points.length - 1].price
  const adjustRatio = basePrice / lastPrice
  for (let i = 0; i < points.length; i++) {
    // 渐进式修正
    const weight = i / (points.length - 1)
    const adj = 1 + (adjustRatio - 1) * weight
    points[i].price = +(points[i].price * adj).toFixed(2)
  }

  return points
}

/* ====================== 缓存 ====================== */
const klineCache = new Map<string, KlineDay[]>()
const intradayCache = new Map<string, MinutePoint[]>()

export function getMockKline(
  stockCode: string,
  basePrice: number,
  netPct: number,
): KlineDay[] {
  const key = `${stockCode}_${Math.round(basePrice)}`
  if (!klineCache.has(key)) {
    klineCache.set(key, generateMockKline(basePrice, netPct, hashStr(stockCode)))
  }
  return klineCache.get(key)!
}

export function getMockIntraday(
  stockCode: string,
  basePrice: number,
  dayPct: number,
): MinutePoint[] {
  const key = `intra_${stockCode}_${Math.round(basePrice)}`
  if (!intradayCache.has(key)) {
    intradayCache.set(key, generateIntraday(basePrice, dayPct, hashStr(stockCode + '_1m')))
  }
  return intradayCache.get(key)!
}

function hashStr(s: string): number {
  let h = 0
  for (let i = 0; i < s.length; i++) {
    h = ((h << 5) - h + s.charCodeAt(i)) | 0
  }
  return h
}
