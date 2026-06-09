/**
 * WebSocket 客户端 - 用于接收证券快讯增量推送
 *
 * 后端 WebSocket 端点（待实现）: ws://localhost:8080/ws/news
 * 消息格式: { type: "news", data: TSecurityNews }
 */

type MessageHandler = (data: any) => void

class NewsWebSocket {
  private ws: WebSocket | null = null
  private url: string
  private handlers: MessageHandler[] = []
  private reconnectTimer: number | null = null
  private reconnectInterval = 5000
  private maxReconnect = 10
  private reconnectCount = 0

  constructor(url: string) {
    this.url = url
  }

  connect() {
    if (this.ws && this.ws.readyState === WebSocket.OPEN) return
    try {
      this.ws = new WebSocket(this.url)
      this.ws.onopen = () => {
        console.log('[WebSocket] 已连接:', this.url)
        this.reconnectCount = 0
      }
      this.ws.onmessage = (event) => {
        try {
          const msg = JSON.parse(event.data)
          this.handlers.forEach((fn) => fn(msg))
        } catch {
          console.warn('[WebSocket] 消息解析失败:', event.data)
        }
      }
      this.ws.onclose = () => {
        console.log('[WebSocket] 已断开')
        this.tryReconnect()
      }
      this.ws.onerror = (e) => {
        console.error('[WebSocket] 连接错误')
      }
    } catch {
      this.tryReconnect()
    }
  }

  private tryReconnect() {
    if (this.reconnectCount >= this.maxReconnect) {
      console.warn('[WebSocket] 已达最大重连次数，停止重连')
      return
    }
    if (this.reconnectTimer) clearTimeout(this.reconnectTimer)
    this.reconnectCount++
    console.log(
      `[WebSocket] ${this.reconnectInterval / 1000}s 后尝试第 ${this.reconnectCount} 次重连`,
    )
    this.reconnectTimer = window.setTimeout(() => {
      this.connect()
    }, this.reconnectInterval)
  }

  onMessage(handler: MessageHandler) {
    this.handlers.push(handler)
    return () => {
      this.handlers = this.handlers.filter((h) => h !== handler)
    }
  }

  disconnect() {
    if (this.reconnectTimer) clearTimeout(this.reconnectTimer)
    if (this.ws) {
      this.ws.close()
      this.ws = null
    }
    this.handlers = []
  }
}

// 单例导出（后端 WebSocket 端点实现后取消注释即可使用）
// export const newsWs = new NewsWebSocket('ws://localhost:8080/ws/news')

export { NewsWebSocket }
