import axios from 'axios'

// 根据环境变量设置 API 基础 URL
const API_BASE_URL = process.env.NODE_ENV === 'production' 
 ? '/api' // 生产环境使用相对路径，适用于前后端部署在同一域名下
 : 'http://localhost:8123/api' // 开发环境指向本地后端服务

// 创建axios实例
const request = axios.create({
  baseURL: API_BASE_URL,
  timeout: 60000
})

// 封装SSE连接（GET方式）
export const connectSSE = (url, params, onMessage, onError) => {
  // 构建带参数的URL
  const queryString = Object.keys(params)
    .map(key => `${encodeURIComponent(key)}=${encodeURIComponent(params[key])}`)
    .join('&')
  
  const fullUrl = `${API_BASE_URL}${url}?${queryString}`
  
  // 创建EventSource
  const eventSource = new EventSource(fullUrl)
  
  eventSource.onmessage = event => {
    let data = event.data
    
    // 检查是否是特殊标记
    if (data === '[DONE]') {
      if (onMessage) onMessage({ data: '[DONE]' })
    } else {
      // 处理普通消息
      if (onMessage) onMessage(data)
    }
  }
  
  eventSource.onerror = error => {
    if (onError) onError(error)
    eventSource.close()
  }
  
  // 返回eventSource实例，以便后续可以关闭连接
  return eventSource
}

// 封装POST方式的SSE连接（用于发送复杂参数）
export const connectSSEPost = (url, body, onMessage, onError) => {
  const fullUrl = `${API_BASE_URL}${url}`
  const controller = new AbortController()
  let messageHandler = onMessage || null
  let errorHandler = onError || null

  // 启动异步读取流
  fetch(fullUrl, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    body: JSON.stringify(body),
    signal: controller.signal
  })
  .then(response => {
    if (!response.ok) {
      throw new Error(`HTTP error! status: ${response.status}`)
    }

    const reader = response.body.getReader()
    const decoder = new TextDecoder()
    let buffer = ''

    function readStream() {
      return reader.read().then(({ done, value }) => {
        if (done) {
          if (messageHandler) messageHandler({ data: '[DONE]' })
          return
        }

  buffer += decoder.decode(value, { stream: true })
  // 按 SSE 规范，事件之间用双换行分隔（\n\n 或 \r\n\r\n）
  const parts = buffer.split(/\r?\n\r?\n/)
        buffer = parts.pop() || ''

        for (const part of parts) {
          if (!part) continue
          
          const lines = part.split(/\r?\n/)
          const dataLines = []
          
          for (const rawLine of lines) {
            const line = rawLine.trimEnd()
            if (line.startsWith('data:')) {
              dataLines.push(line.replace(/^data:\s?/, ''))
            }
          }
          
          if (dataLines.length > 0 && messageHandler) {
            // 保留 data 行之间的换行（多行 data 应当通过换行保留语义）
            const data = dataLines.join('\n')
            messageHandler({ data })
          }
        }

        return readStream()
      }).catch(error => {
        if (errorHandler) errorHandler(error)
      })
    }

    return readStream()
  })
  .catch(error => {
    if (errorHandler) errorHandler(error)
  })

  // 返回轻量的 EventSource-like 对象
  return {
    set onmessage(fn) { messageHandler = fn },
    get onmessage() { return messageHandler },
    set onerror(fn) { errorHandler = fn },
    get onerror() { return errorHandler },
    close() { controller.abort() }
  }
}

// Ask模式聊天（支持RAG配置）
export const chatByAsk = (requestBody) => {
  return connectSSEPost('/ai/chat/ask/sse', requestBody)
}

// Agent模式聊天
export const chatByAgent = (message, model) => {
  const params = { message }
  if (model) {
    params.model = model
  }
  return connectSSE('/ai/chat/agent/sse', params)
}

// 获取历史聊天记录
export const getChatHistory = (chatId) => {
  return request.get('/ai/chat/history', {
    params: { chatId }
  })
}

export default {
  chatByAsk: chatByAsk,
  chatByAgent: chatByAgent,
  getChatHistory: getChatHistory
} 