class WebSocketManager {
  constructor() {
    this.ws = null
    this.token = null
    this.messageCallback = null
    this.reconnectTimer = null
    this.baseDelay = 1000
    this.maxDelay = 30000
    this.currentDelay = this.baseDelay
    this.isConnecting = false
  }

  connect(token) {
    if (this.ws && this.ws.readyState === WebSocket.OPEN) return
    if (this.isConnecting) return

    this.token = token
    this.isConnecting = true

    try {
      const protocol = location.protocol === 'https:' ? 'wss:' : 'ws:'
      this.ws = new WebSocket(`${protocol}//${location.host}/ws/chat?token=${token}`)

      this.ws.onopen = () => {
        console.log('WebSocket connected')
        this.isConnecting = false
        this.currentDelay = this.baseDelay
        if (this.reconnectTimer) {
          clearTimeout(this.reconnectTimer)
          this.reconnectTimer = null
        }
      }

      this.ws.onmessage = (event) => {
        try {
          const data = JSON.parse(event.data)
          if (this.messageCallback) {
            this.messageCallback(data)
          }
        } catch (e) {
          console.error('WebSocket message parse error:', e)
        }
      }

      this.ws.onclose = (event) => {
        console.log('WebSocket closed:', event.code)
        this.isConnecting = false
        this.ws = null
        this.scheduleReconnect()
      }

      this.ws.onerror = (error) => {
        console.error('WebSocket error:', error)
        this.isConnecting = false
      }
    } catch (e) {
      console.error('WebSocket connection error:', e)
      this.isConnecting = false
      this.scheduleReconnect()
    }
  }

  scheduleReconnect() {
    if (this.reconnectTimer) return
    const delay = this.currentDelay
    console.log(`WebSocket reconnecting in ${delay}ms...`)
    this.reconnectTimer = setTimeout(() => {
      this.reconnectTimer = null
      this.currentDelay = Math.min(this.currentDelay * 2, this.maxDelay)
      if (this.token) {
        this.connect(this.token)
      }
    }, delay)
  }

  disconnect() {
    if (this.reconnectTimer) {
      clearTimeout(this.reconnectTimer)
      this.reconnectTimer = null
    }
    if (this.ws) {
      this.ws.onclose = null
      this.ws.close()
      this.ws = null
    }
    this.token = null
    this.isConnecting = false
  }

  send(toId, content) {
    if (this.ws && this.ws.readyState === WebSocket.OPEN) {
      const message = JSON.stringify({
        toId: toId,
        content: content
      })
      this.ws.send(message)
      return true
    }
    console.warn('WebSocket not connected, cannot send message')
    return false
  }

  onMessage(callback) {
    this.messageCallback = callback
  }

  isConnected() {
    return this.ws && this.ws.readyState === WebSocket.OPEN
  }
}

const wsManager = new WebSocketManager()
export default wsManager
