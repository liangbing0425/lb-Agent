<template>
  <div class="chatIndex-container">
    <ChatSidebar
      :current-chat-id="chatId"
      @new-chat="handleNewChat"
      @temp-chat="handleTempChat"
      @select-chat="handleSelectChat"
    />
    <div class="main-content">
      <div class="header">
        <div class="model-selector">
          <div class="custom-select" @click="toggleDropdown">
            <span class="selected-text">{{ modelOptions[selectedModel] }}</span>
            <span class="dropdown-icon" :class="{ 'rotated': isDropdownOpen }">›</span>
          </div>
          <div class="dropdown-menu" v-if="isDropdownOpen">
            <div 
              class="dropdown-item" 
              v-for="(label, value) in modelOptions" 
              :key="value"
              :class="{ 'selected': selectedModel === value }"
              @click="selectModel(value)"
            >
              {{ label }}
            </div>
          </div>
        </div>
        <h1 class="title">Chat GGG</h1>
        <!-- RAG 配置按钮（移动到 ChatIndex header） -->
        <div class="header-rag-button" @click="openRagConfig" title="RAG 配置">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <circle cx="12" cy="12" r="3"></circle>
            <path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"></path>
          </svg>
        </div>
        
      </div>

      <div class="content-wrapper">
        <div class="chat-area">
          <ChatRoom
            ref="chatRoomRef"
            :messages="messages"
            :connection-status="connectionStatus"
            :chat-mode="selectedChatMode"
            :ai-type="selectedChatMode === 'agent' ? 'agent' : 'ask'"
            @send-message="sendMessage"
            @stop-generation="stopGeneration"
            @mode-change="handleModeChange"
          />
        </div>
      </div>

      <div class="footer-container">
        <!--<AppFooter />-->
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { useHead } from '@vueuse/head'
import ChatRoom from '../components/ChatRoom.vue'
import ChatSidebar from '../components/ChatSidebar.vue'
import AppFooter from '../components/AppFooter.vue'
import { chatByAsk, chatByAgent, getChatHistory } from '../api'

// 设置页面标题和元数据
useHead({
  title: 'Chat GGG - LLM',
  meta: [
    {
      name: 'description',
      content: '帮你解答各种问题'
    },
    {
      name: 'keywords',
      content: 'AI聊天,AI智能体'
    }
  ]
})

const router = useRouter()
const messages = ref([])
const chatId = ref('')
const connectionStatus = ref('disconnected')
const selectedModel = ref('qwen3-0.6b')
const isDropdownOpen = ref(false)
const chatRoomRef = ref(null)
const modelOptions = {
  'qwen3-0.6b': 'Qwen3-0.6B',
  'qwen3.5-0.8b': 'Qwen3.5-0.8B',
  'qwen-plus': 'Qwen-Plus'
}

// 打开 RAG 配置面板（通过 child component 的 toggleRagConfig）
const openRagConfig = () => {
  if (chatRoomRef.value && typeof chatRoomRef.value.toggleRagConfig === 'function') {
    chatRoomRef.value.toggleRagConfig()
  }
}

// 聊天模式：ask => 普通问答，agent => 智能体对话
const selectedChatMode = ref('ask')
const modeOptions = {
  ask: 'Ask',
  agent: 'Agent'
}
let eventSource = null

// 生成随机会话ID
const generateChatId = () => {
  return 'user_' + Math.random().toString(36).substring(2, 10)
}

// 添加消息到列表（支持 contentSegments：[{type: 'TEXT'|'TOOL_CALL', text: string}]）
const addMessage = (content, isUser, options = {}) => {
  // 如果调用者在 options 中显式提供了 time（包括 null），则使用该值；
  // 否则默认使用当前时间。这样可以在加载历史消息时传入 { time: null }
  // 来避免为历史消息填充当前时间戳。
  const time = Object.prototype.hasOwnProperty.call(options, 'time') ? options.time : new Date().getTime()
  messages.value.push({
    content: content || '',
    // 结构化的内容片段，优先使用 segments 渲染；方便区分 TEXT / TOOL_CALL
    contentSegments: options.contentSegments || [],
    isUser,
    time,
    isThinking: options.isThinking || false,
    documents: options.documents || null,
    ...options
  })
}

// 发送消息
const sendMessage = (message) => {
  addMessage(message, true)
  
  // 连接SSE
  if (eventSource) {
    eventSource.close()
  }
  
  // 清除之前消息的暂停状态
  for (let i = 0; i < messages.value.length; i++) {
    if (messages.value[i].isPaused) {
      const msg = messages.value[i]
      const hasContent = msg.content && msg.content.trim()
      // 只有有内容的消息才清除暂停状态，无内容的消息保持"本次回答已暂停"显示
      messages.value[i] = {
        ...msg,
        isPaused: hasContent ? false : true,
        isThinking: hasContent ? false : msg.isThinking
      }
    }
  }
  
  // 创建一个带"思考中"状态的AI回复消息
  const aiMessageIndex = messages.value.length
  addMessage('', false, { isThinking: true })
  
  connectionStatus.value = 'connecting'
  // 根据所选模式选择不同的 SSE 接口
  if (selectedChatMode.value === 'agent') {
    // 智能体对话（Agent）
    eventSource = chatByAgent(message, selectedModel.value)
  } else {
    // 普通问答（Ask）（保留 chatId）
    // 获取RAG配置
    const ragConfig = chatRoomRef.value?.getRagConfig() || {
      topK: 3,
      similarityThreshold: 0.5,
      metadataFilter: '',
      enableQueryRewrite: false,
      enableMultiQuery: false
    }
    
    // 构建请求体
    const requestBody = {
      message: message,
      chatId: chatId.value,
      model: selectedModel.value,
      ragConfig: ragConfig
    }
    
    eventSource = chatByAsk(requestBody)
  }
  
  // 监听SSE消息：把流按类型追加为结构化的 contentSegments
  eventSource.onmessage = (event) => {
    const data = event.data
    if (data && data !== '[DONE]') {
      try {
        // 尝试解析 JSON 格式的响应
        const response = JSON.parse(data)
        console.log('Response:', response)
        if (aiMessageIndex >= messages.value.length) return

        if (response.type === 'TEXT') {
          // 文本类型 - 流式追加：如果上一个段是 TEXT，则追加到其 text 中，避免每个块都渲染成独立段落
          const text = response.text || ''
          // 确保 contentSegments 数组存在
          if (!messages.value[aiMessageIndex].contentSegments) {
            messages.value[aiMessageIndex].contentSegments = []
          }
          const segs = messages.value[aiMessageIndex].contentSegments
          const last = segs[segs.length - 1]
          if (last && last.type === 'TEXT') {
            // 直接拼接，不添加额外分隔符（后端或 markdown 规则负责换行语义）
            last.text = String(last.text || '') + String(text || '')
          } else {
            segs.push({ type: 'TEXT', text })
          }
          messages.value[aiMessageIndex].isThinking = false
        } else if (response.type === 'TOOL_CALL') {
          // 工具调用 - 追加 TOOL_CALL 段
          const text = response.text || ''
          const seg = { type: 'TOOL_CALL', text }
          if (!messages.value[aiMessageIndex].contentSegments) {
            messages.value[aiMessageIndex].contentSegments = []
          }
          messages.value[aiMessageIndex].contentSegments.push(seg)
          messages.value[aiMessageIndex].isThinking = false
        } else if (response.type === 'DOC_REFERENCES') {
          // 文档引用类型
          const documents = response.documents || []
          if (documents.length > 0) {
            // 将文档引用信息存储到 references 字段，不显示在消息内容中
            const references = documents.map(doc => ({
              id: doc.id,
              title: doc.content || '',  // 使用 content 作为标题
              score: doc.score
            }))
            // 更新到当前AI消息
            messages.value[aiMessageIndex].references = references
          }
        }
      } catch (e) {
        // 兼容非 JSON 的流式返回（例如后端直接返回纯文本分片）
        if (aiMessageIndex < messages.value.length) {
          const text = data
          const seg = { type: 'TEXT', text }
          if (!messages.value[aiMessageIndex].contentSegments) {
            messages.value[aiMessageIndex].contentSegments = []
          }
          messages.value[aiMessageIndex].contentSegments.push(seg)
          messages.value[aiMessageIndex].isThinking = false
        }
      }
    }
    
    if (data === '[DONE]') {
      if (aiMessageIndex < messages.value.length) {
        messages.value[aiMessageIndex].isThinking = false
      }
      connectionStatus.value = 'disconnected'
      eventSource.close()
    }
  }
  
  // 监听SSE错误
  eventSource.onerror = (error) => {
    console.error('SSE Error:', error)
    // 清除思考状态
    if (aiMessageIndex < messages.value.length) {
      messages.value[aiMessageIndex].isThinking = false
      if (!messages.value[aiMessageIndex].content) {
        messages.value[aiMessageIndex].content = '连接出错，请重试'
      }
    }
    connectionStatus.value = 'error'
    eventSource.close()
  }
}

// 返回主页
const goBack = () => {
  router.push('/')
}

// 处理新建对话
const handleNewChat = () => {
  chatId.value = generateChatId()
  messages.value = []
  addMessage('你好~，我是Chat GGG，如果能解决你的问题，我很开心~', false)
}

// 处理临时对话
const handleTempChat = () => {
  const tempId = 'temp_' + Math.random().toString(36).substring(2, 10)
  chatId.value = tempId
  messages.value = []
  addMessage('你好~，我是Chat GGG，临时对话已创建', false)
}

// 处理选择对话
const handleSelectChat = async (selectedChatId) => {
  chatId.value = selectedChatId
  messages.value = []
  
  try {
    // 加载该对话的历史消息
    const response = await getChatHistory(selectedChatId)
    const historyMessages = response.data || []
    
    addMessage('你好~，我是Chat GGG，如果能解决你的问题，我很开心~', false, { time: null })
    // 转换后端消息格式为前端格式
    historyMessages.forEach(msg => {
      // 加载历史消息时不填充时间（传入 time: null）以便前端不显示“当前时间”占位
      addMessage(
        msg.text || '', 
        msg.messageType === 'USER',
        { time: null }
      )
    })
    console.log()
  } catch (error) {
    console.error('加载历史消息失败:', error)
    addMessage('加载对话历史失败，请重试', false)
  }
}

// 切换下拉菜单
const toggleDropdown = () => {
  isDropdownOpen.value = !isDropdownOpen.value
}

// 选择模型
const selectModel = (value) => {
  selectedModel.value = value
  isDropdownOpen.value = false
}

// 页面加载时添加欢迎消息
onMounted(() => {
  // 生成聊天ID
  chatId.value = generateChatId()
  
  // 添加欢迎消息
  addMessage('你好~，我是Chat GGG，如果能解决你的问题，我很开心~', false)
})

// 处理子组件发来的模式变更事件
const handleModeChange = (mode) => {
  if (mode === 'ask' || mode === 'agent') {
    selectedChatMode.value = mode
  }
}

// 组件销毁前关闭SSE连接
onBeforeUnmount(() => {
  if (eventSource) {
    eventSource.close()
  }
})

// 停止生成
const stopGeneration = () => {
  if (eventSource) {
    eventSource.close()
    eventSource = null
  }

  // 找到最后一条 AI 消息并标记为已暂停
  for (let i = messages.value.length - 1; i >= 0; i--) {
    if (!messages.value[i].isUser) {
      // 使用 Object.assign 确保响应性更新
      const msg = messages.value[i]
      const isThinking = msg.isThinking
      const hasContent = msg.content && msg.content.trim()

      messages.value[i] = {
        ...msg,
        isPaused: true,
        isThinking: isThinking && !hasContent // 思考中且无内容则保持thinking状态
      }
      break
    }
  }

  connectionStatus.value = 'disconnected'
}
</script>

<style scoped>
.chatIndex-container {
  display: flex;
  flex-direction: row;
  min-height: 100vh;
  background-color: #1a1a1a;
}

.main-content {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 8px 24px;
  background-color: #1a1a1a;
  color: white;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.3);
  border-bottom: 1px solid #3a3a3a;
  z-index: 10;
  position: relative;
}

.model-selector {
  flex: 0 0 auto;
  position: relative;
}

.custom-select {
  background-color: #1a1a1a;
  color: #fff;
  border: none;
  border-radius: 8px;
  padding: 0px 6px;
  font-size: 12px;
  cursor: pointer;
  transition: all 0.2s;
  display: flex;
  align-items: center;
  gap: 8px;
}

.custom-select:hover {
  background-color: #2a2a2a;
}

.selected-text {
  flex: 1;
}

.dropdown-icon {
  font-size: 16px;
  transition: transform 0.3s ease;
  color: #888;
  transform: rotate(-90deg);
}

.dropdown-icon.rotated {
  transform: rotate(90deg);
}

.dropdown-menu {
  position: absolute;
  top: calc(100% + 4px);
  left: 0;
  background-color: #2a2a2a;
  border: 1px solid #3a3a3a;
  border-radius: 8px;
  overflow: hidden;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.3);
  z-index: 100;
  white-space: nowrap;
}

.dropdown-item {
  padding: 8px 12px;
  width: auto;
  font-size: 12px;
  cursor: pointer;
  transition: background-color 0.2s;
}

.dropdown-item:hover {
  background-color: #3a3a3a;
}

.dropdown-item.selected {
  background-color: #4a4a4a;
  color: #fff;
}

.model-select option {
  background-color: #333;
  color: #fff;
}

.back-button {
  font-size: 16px;
  cursor: pointer;
  display: flex;
  align-items: center;
  transition: opacity 0.2s;
}

.back-button:hover {
  opacity: 0.8;
}

.back-button:before {
  content: '←';
  margin-right: 8px;
}

.title {
  font-size: 18px;
  font-weight: bold;
  margin: 0;
  position: absolute;
  left: 50%;
  transform: translateX(-50%);
}

.header-rag-button {
  position: absolute;
  right: 16px;
  width: 36px;
  height: 36px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 8px;
  cursor: pointer;
  color: #cbd5e1;
}
.header-rag-button:hover {
  background-color: rgba(255,255,255,0.04);
}

.chat-id {
  font-size: 14px;
  opacity: 0.8;
}

.content-wrapper {
  display: flex;
  flex-direction: column;
  flex: 1;
  overflow: hidden;
}

.chat-area {
  flex: 1;
  padding: 1px;
  overflow: hidden;
  position: relative;
}

.footer-container {
  margin-top: auto;
}

/* 响应式样式 */
@media (max-width: 768px) {
  .header {
    padding: 12px 16px;
  }

  .title {
    font-size: 18px;
  }

  .chat-id {
    font-size: 12px;
  }
}

@media (max-width: 480px) {
  .chatIndex-container {
    flex-direction: column;
  }
}

</style> 