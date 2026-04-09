<template>
  <div class="chat-container">
    <!-- 聊天记录区域 -->
    <div class="chat-messages" ref="messagesContainer">
      <div v-for="(msg, index) in messages" :key="index" class="message-wrapper">
        <!-- AI消息 -->
        <div v-if="!msg.isUser"
             class="message ai-message"
             :class="[msg.type]">
          <div class="avatar ai-avatar">
            <AiAvatarFallback/>
          </div>
          <div class="message-body">
            <div class="message-bubble">
              <div class="message-content">
                <!-- 思考中状态 -->
                <span v-if="msg.isThinking && !msg.isPaused" class="thinking-text">
                  思考中<span class="thinking-dots"></span>
                </span>
                <!-- 思考中暂停 -->
                <span v-else-if="msg.isThinking && msg.isPaused" class="paused-text">
                  本次回答已暂停
                </span>
                <template v-else>
                  <template v-if="msg.contentSegments && msg.contentSegments.length">
                    <template v-for="(seg, si) in msg.contentSegments" :key="si">
                      <span v-if="seg.type === 'TOOL_CALL'" class="tool-call">{{ seg.text }}</span>
                      <div v-else class="text-seg" v-html="toHtml(seg.text)"></div>
                    </template>
                  </template>
                  <div v-else class="text-seg" v-html="toHtml(msg.content)"></div>
                </template>
                <!-- 打字光标 -->
                <span v-if="connectionStatus === 'connecting' && index === messages.length - 1 && !msg.isThinking" class="typing-indicator">▋</span>
              </div>
            </div>
            <!-- AI消息操作栏 - 暂停时也显示 -->
            <div v-if="!msg.isUser && (msg.isPaused || !msg.isThinking)" class="message-actions">
              <div class="tooltip-wrapper">
                <button
                  @click="copyMessage(getMessageText(msg))"
                  class="action-btn copy-btn"
                >
                  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <rect x="9" y="9" width="13" height="13" rx="2" ry="2"></rect>
                    <path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"></path>
                  </svg>
                </button>
                <span class="tooltip-text">复制</span>
              </div>
              <div
                v-if="msg.references && msg.references.length > 0"
                class="source-btn-wrapper"
              >
                <button class="source-btn">
                  源
                </button>
                <div class="source-dropdown">
                  <div class="source-dropdown-header">引用{{ msg.references.length }}篇文档作为参考</div>
                  <div class="source-list">
                    <div
                      v-for="(ref, idx) in msg.references"
                      :key="idx"
                      class="source-item"
                      :title="ref.title"
                    >
                      <div class="source-item-title">{{ ref.title }}</div>
                    </div>
                  </div>
                </div>
              </div>
              <div v-if="msg.time" class="message-time">{{ formatTime(msg.time) }}</div>
            </div>
          </div>
        </div>
        
        <!-- 用户消息 -->
        <div v-else class="message user-message" :class="[msg.type]">
          <div class="message-body">
            <div class="message-bubble">
              <div class="message-content">{{ msg.content }}</div>
            </div>
            <div class="message-actions user-actions">
              <div class="tooltip-wrapper">
                <button 
                  @click="copyMessage(getMessageText(msg))" 
                  class="action-btn copy-btn"
                >
                  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <rect x="9" y="9" width="13" height="13" rx="2" ry="2"></rect>
                    <path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"></path>
                  </svg>
                </button>
                <span class="tooltip-text">复制</span>
              </div>
              <div v-if="msg.time" class="message-time">{{ formatTime(msg.time) }}</div>
            </div>
          </div>
          <div class="avatar user-avatar">
            <div class="avatar-placeholder">我</div>
          </div>
        </div>
      </div>
      <!-- 暂停提示 -->
      <div v-if="hasPausedWithContent" class="chat-paused-notice">
        你已暂停本次回答
      </div>
    </div>
    <!-- 滚动到底部按钮 - 固定在聊天区域底部 -->
    <button
      v-if="!isAtBottom"
      @click="scrollToEnd"
      class="scroll-to-bottom-btn"
    >
      <svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3">
        <polyline points="7,8 12,14 17,8"></polyline>
      </svg>
    </button>
    <!-- 输入区域 -->
    <div class="chat-input-container">
      <!-- 底部渐变阴影 - 跟随输入框高度 -->
      <div class="bottom-gradient-shadow"></div>
      <div class="chat-input">
        <div class="input-wrapper">
          <textarea
            v-model="inputMessage"
            ref="textareaRef"
            @input="autoResize"
            @keydown.enter="handleEnterKey"
            placeholder="期待您的问题，shift+enter换行"
            class="input-box"
          ></textarea>
          <!-- 模式选择器：放在输入框内部左下角 -->
          <div class="mode-selector">
            <div class="custom-select" @click="toggleModeDropdown">
              <span class="selected-text">{{ modeOptions[chatMode] }}</span>
              <span class="dropdown-icon" :class="{ 'rotated': isModeDropdownOpen }">›</span>
            </div>
            <div class="dropdown-menu" v-if="isModeDropdownOpen">
              <div 
                class="dropdown-item" 
                v-for="(label, value) in modeOptions" 
                :key="value"
                :class="{ 'selected': chatMode === value }"
                @click="selectMode(value)"
              >
                <span class="checkmark">{{ chatMode === value ? '✔' : '' }}</span>
                <span class="dropdown-label">{{ label }}</span>
              </div>
            </div>
          </div>
          <button 
            @click="sendMessage" 
            class="send-button"
            :class="{ 'stop-button': connectionStatus === 'connecting' }"
            :disabled="connectionStatus !== 'connecting' && !inputMessage.trim()"
          >
            <!-- 暂停按钮图标 -->
            <svg v-if="connectionStatus === 'connecting'" width="16" height="16" viewBox="0 0 24 24" fill="currentColor">
              <rect x="6" y="4" width="4" height="16" rx="1"></rect>
              <rect x="14" y="4" width="4" height="16" rx="1"></rect>
            </svg>
            <!-- 发送按钮图标 -->
            <svg v-else width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
              <line x1="22" y1="2" x2="11" y2="13"></line>
              <polygon points="22 2 15 22 11 13 2 9 22 2"></polygon>
            </svg>
          </button>
        </div>
      </div>
      <div class="footer">内容由GGG生成，仅供参考</div>
    </div>
    
    <!-- RAG配置面板 -->
    <div v-if="isRagConfigOpen && chatMode === 'ask'" class="rag-config-panel">
      <div class="rag-config-header">
        <span>RAG 配置</span>
        <button class="close-btn" @click="toggleRagConfig">×</button>
      </div>
      <div class="rag-config-content">
        <div class="config-item">
          <label>文档检索数 (Top K)</label>
          <input 
            type="number" 
            v-model.number="ragConfig.topK" 
            min="1" 
            max="20"
            class="config-input"
          />
        </div>
        <div class="config-item">
          <label>检索匹配阈值 (0-1)</label>
          <input 
            type="number" 
            v-model.number="ragConfig.similarityThreshold" 
            min="0" 
            max="1" 
            step="0.1"
            class="config-input"
          />
        </div>
        <div class="config-item">
          <label>文件名过滤</label>
          <input 
            type="text" 
            v-model="ragConfig.metadataFilter" 
            placeholder="可选，用于过滤文档"
            class="config-input"
          />
        </div>
        <div class="config-item checkbox-item">
          <label>
            <input type="checkbox" v-model="ragConfig.enableQueryRewrite" />
            <span>启用查询重写</span>
          </label>
        </div>
        <div class="config-item checkbox-item">
          <label>
            <input type="checkbox" v-model="ragConfig.enableMultiQuery" />
            <span>启用多查询扩展</span>
          </label>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onUnmounted, nextTick, watch, computed } from 'vue'
import AiAvatarFallback from './AiAvatarFallback.vue'

const props = defineProps({
  messages: {
    type: Array,
    default: () => []
  },
  connectionStatus: {
    type: String,
    default: 'disconnected'
  },
  // 当前聊天模式：ask | agent
  chatMode: {
    type: String,
    default: 'ask'
  }
})

const emit = defineEmits(['send-message', 'stop-generation', 'mode-change', 'rag-config-change'])

const inputMessage = ref('')
const messagesContainer = ref(null)
const textareaRef = ref(null)
const isAtBottom = ref(true)
const isModeDropdownOpen = ref(false)
const isRagConfigOpen = ref(false)
const modeOptions = {
  ask: 'Ask',
  agent: 'Agent'
}

// RAG配置
const ragConfig = reactive({
  topK: 3,
  similarityThreshold: 0.5,
  metadataFilter: '',
  enableQueryRewrite: false,
  enableMultiQuery: false
})

// 检测是否有暂停且有内容的AI消息
const hasPausedWithContent = computed(() => {
  for (let i = props.messages.length - 1; i >= 0; i--) {
    const msg = props.messages[i]
    const hasContent = (msg.content && String(msg.content).trim()) || (msg.contentSegments && msg.contentSegments.some(s => s.text && String(s.text).trim()))
    if (!msg.isUser && msg.isPaused && !msg.isThinking && hasContent) {
      return true
    }
  }
  return false
})

// 自动调整输入框高度
const autoResize = () => {
  if (textareaRef.value) {
    textareaRef.value.style.height = 'auto'
    const newHeight = Math.min(textareaRef.value.scrollHeight, 300)
    textareaRef.value.style.height = newHeight + 'px'
  }
}

// 处理回车键：Enter 发送，Shift+Enter 换行
const handleEnterKey = (event) => {
  if (event.shiftKey) {
    // Shift+Enter → 不阻止默认行为，允许换行
    return
  }
  // 单独 Enter → 发送消息
  event.preventDefault()
  sendMessage()
}

// 发送消息
const sendMessage = () => {
  if (props.connectionStatus === 'connecting') {
    // 正在生成时点击按钮，触发暂停
    emit('stop-generation')
  } else {
    // 正常发送消息
    if (!inputMessage.value.trim()) return
    emit('send-message', inputMessage.value)
    inputMessage.value = ''
    // 重置输入框高度
    if (textareaRef.value) {
      textareaRef.value.style.height = '120px'
    }
  }
}

// 模式下拉控制
const toggleModeDropdown = (e) => {
  isModeDropdownOpen.value = !isModeDropdownOpen.value
}

const selectMode = (value) => {
  isModeDropdownOpen.value = false
  // 向父组件通知模式变更
  emit('mode-change', value)
}

// RAG配置面板控制
const toggleRagConfig = () => {
  isRagConfigOpen.value = !isRagConfigOpen.value
}

// 获取RAG配置（供父组件调用）
const getRagConfig = () => {
  return { ...ragConfig }
}

// 暴露方法给父组件
defineExpose({
  getRagConfig,
  toggleRagConfig
})

// 获取消息纯文本（合并 contentSegments 或回退到 content 字段）
const getMessageText = (msg) => {
  if (!msg) return ''
  if (msg.contentSegments && msg.contentSegments.length) {
    return msg.contentSegments.map(s => s.text).join('')
  }
  return msg.content || ''
}

// 复制消息内容
const copyMessage = async (content) => {
  try {
    await navigator.clipboard.writeText(content)
    // 显示复制成功提示
  const showToast = (message) => {
    const toast = document.createElement('div')
    toast.textContent = message
    toast.style.cssText = `
      position: fixed;
      top: 20px;
      left: 50%;
      transform: translateX(-50%);
      background-color: rgba(0, 0, 0, 0.8);
      color: white;
      padding: 10px 20px;
      border-radius: 4px;
      font-size: 14px;
      z-index: 9999;
      animation: fadeInOut 2s ease-in-out;
    `
    document.body.appendChild(toast)
    setTimeout(() => {
      document.body.removeChild(toast)
    }, 2000)
  }

  // 添加CSS动画
  const style = document.createElement('style')
  style.textContent = `
    @keyframes fadeInOut {
      0% { opacity: 0; transform: translateX(-50%) translateY(-10px); }
      20% { opacity: 1; transform: translateX(-50%) translateY(0); }
      80% { opacity: 1; transform: translateX(-50%) translateY(0); }
      100% { opacity: 0; transform: translateX(-50%) translateY(-10px); }
    }
  `
  document.head.appendChild(style)

  showToast('复制成功')

  } catch (err) {
    console.error('复制失败:', err)
  }
}

// 格式化时间
const formatTime = (timestamp) => {
  const date = new Date(timestamp)
  return date.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
}

// 简易安全的 Markdown 转换器（支持代码块、行内代码、粗体、斜体、标题、链接、无序列表、换行）
const escapeHtml = (unsafe) => {
  if (unsafe === null || unsafe === undefined) return ''
  return String(unsafe)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;')
}

const markdownToHtml = (text) => {
  if (!text) return ''
  let s = String(text)

  // escape first
  s = escapeHtml(s)

  // code blocks ``` ```
  s = s.replace(/```([\s\S]*?)```/g, (m, code) => {
    return `<pre><code>${escapeHtml(code)}</code></pre>`
  })

  // headings # ... (h1-h6)
  s = s.replace(/^###### (.*)$/gm, '<h6>$1</h6>')
  s = s.replace(/^##### (.*)$/gm, '<h5>$1</h5>')
  s = s.replace(/^#### (.*)$/gm, '<h4>$1</h4>')
  s = s.replace(/^### (.*)$/gm, '<h3>$1</h3>')
  s = s.replace(/^## (.*)$/gm, '<h2>$1</h2>')
  s = s.replace(/^# (.*)$/gm, '<h1>$1</h1>')

  // unordered lists: lines starting with - or *
  s = s.replace(/(^|\n)([ \t]*[-*] .+(?:\n[ \t]*[-*] .+)*)/g, (m, prefix, listBlock) => {
    const items = listBlock.split(/\n/).map(l => l.replace(/^[ \t]*[-*] /, ''))
    return prefix + '<ul>' + items.map(i => `${i}`).join('') + '</ul>'
  })

  // links [text](url)
  s = s.replace(/\[([^\]]+)\]\((https?:\/\/[^)\s]+)\)/g, '<a href="$2" target="_blank" rel="noopener noreferrer">$1</a>')

  // bold **text**
  s = s.replace(/\*\*(.*?)\*\*/g, '<strong>$1</strong>')
  // italic *text* or _text_
  s = s.replace(/(^|[^*])\*(?!\*)([^*]+)\*(?!\*)/g, '$1<em>$2</em>')
  s = s.replace(/_([^_]+)_/g, '<em>$1</em>')

  // inline code `code`
  s = s.replace(/`([^`]+)`/g, '<code>$1</code>')

  // paragraphs: split by double newlines
  const parts = s.split(/\n{2,}/g).map(p => p.trim()).filter(Boolean)
  s = parts.map(p => p.replace(/\n/g, '<br>')).map(p => `<p>${p}</p>`).join('')

  return s
}

const toHtml = (text) => {
  return markdownToHtml(text || '')
}

// 自动滚动到底部
const scrollToBottom = async () => {
  await nextTick()
  if (messagesContainer.value) {
    messagesContainer.value.scrollTop = messagesContainer.value.scrollHeight
    isAtBottom.value = true
  }
}

// 监听滚动，判断是否在底部
const handleScroll = () => {
  if (messagesContainer.value) {
    const { scrollTop, scrollHeight, clientHeight } = messagesContainer.value
    // 距离底部小于10px视为在底部
    isAtBottom.value = scrollHeight - scrollTop - clientHeight < 10
  }
}

// 点击按钮滚动到底部
const scrollToEnd = () => {
  scrollToBottom()
}

// 监听消息变化与内容变化，自动滚动
watch(() => props.messages.length, () => {
  scrollToBottom()
})

watch(() => props.messages.map(m => (m.content || '') + (m.contentSegments ? m.contentSegments.map(s => s.text).join('') : '')).join(''), () => {
  scrollToBottom()
})

onMounted(() => {
  scrollToBottom()
  // 添加滚动监听
  if (messagesContainer.value) {
    messagesContainer.value.addEventListener('scroll', handleScroll)
  }
})

onUnmounted(() => {
  // 移除滚动监听
  if (messagesContainer.value) {
    messagesContainer.value.removeEventListener('scroll', handleScroll)
  }
})
</script>

<style scoped>
.chat-container {
  display: flex;
  flex-direction: column;
  background-color: #1a1a1a;
  border-radius: 8px;
  overflow: hidden;
  position: relative;
  height: 92vh;
}

.chat-messages {
  flex: 1;
  overflow-y: auto;
  padding: 16px;
  display: flex;
  flex-direction: column;
  scrollbar-width: none; /* Firefox */
  -ms-overflow-style: none; /* IE & Edge */
  padding-bottom: 10px;
  position: relative;
}

.bottom-gradient-shadow {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  height: 20px;
  pointer-events: none;
  background: linear-gradient(
    to bottom,
    rgba(26, 26, 26, 0) 0%,
    rgba(26, 26, 26, 0.3) 30%,
    rgba(26, 26, 26, 0.6) 60%,
    rgba(26, 26, 26, 0.9) 90%,
    #1a1a1a 100%
  );
  transform: translateY(-100%);
  z-index: 10;
}

/* 滚动到底部按钮 */
.scroll-to-bottom-btn {
  padding: 0;
  position: absolute;
  bottom: 170px;
  left: 50%;
  transform: translateX(-50%);
  width: 16px;
  height: 16px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.1);
  border: 1px solid rgba(255, 255, 255, 0.2);
  color: rgba(255, 255, 255, 0.7);
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 15;
  transition: all 0.2s ease;
  backdrop-filter: blur(4px);
  outline: none; /* 移除点击/聚焦时的默认白色边框 */
}

.scroll-to-bottom-btn:hover {
  background: rgba(255, 255, 255, 0.2);
  color: rgba(255, 255, 255, 0.9);
  transform: translateX(-50%) scale(1.1);
}

.scroll-to-bottom-btn svg {
  animation: bounce 2s infinite;
}

@keyframes bounce {
  0%, 20%, 50%, 80%, 100% {
    transform: translateY(0);
  }
  40% {
    transform: translateY(3px);
  }
  60% {
    transform: translateY(2px);
  }
}

/* 隐藏Webkit浏览器的滚动条 */
.chat-messages::-webkit-scrollbar {
  display: none;
}

.message-wrapper {
  margin-bottom: 0px;
  display: flex;
  flex-direction: column;
  width: 100%;
}

.message {
  display: flex;
  align-items: flex-start;
  max-width: 85%;
  margin-bottom: 8px;
}

.user-message {
  margin-left: auto; /* 用户消息靠右 */
  flex-direction: row; /* 正常顺序，先气泡后头像 */
}

.ai-message {
  margin-right: auto; /* AI消息靠左 */
}

.avatar {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  overflow: hidden;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
}

.user-avatar {
  margin-left: 8px; /* 用户头像在右侧，左边距 */
}

.ai-avatar {
  margin-right: 8px; /* AI头像在左侧，右边距 */
}

.avatar-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background-color: #718dac;
  color: white;
  font-weight: bold;
}

.message-body {
  display: flex;
  flex-direction: column;
  max-width: 100%;
}

.message-bubble {
  padding: 12px;
  border-radius: 18px;
  position: relative;
  word-wrap: break-word;
  min-width: 100px; /* 最小宽度 */
}

.user-message .message-bubble {
  background-color: #353637;
  color: white;
  border-bottom-right-radius: 4px;
  text-align: left;
}

.ai-message .message-bubble {
  background-color: #3a3a3a;
  color: #fff;
  border-bottom-left-radius: 4px;
  text-align: left;
}

.message-content {
  font-size: 16px;
  line-height: 1.5;
  white-space: pre-wrap;
}

.message-time {
  font-size: 12px;
  opacity: 0.7;
  margin-top: 4px;
  text-align: right;
  color: #a3a3a3
}

.chat-input-container {
  display: flex;
  flex-direction: column;
  background-color: #1a1a1a;
  z-index: 100;
  width: 100%;
  position: relative;
}

.chat-input {
  display: flex;
  box-sizing: border-box;
  width: 100%;
  padding: 0px 16px 0 16px;
}

.input-wrapper {
  flex-grow: 1;
  position: relative;
}

.input-box {
  width: 100%;
  border: 1px solid #3a3a3a;
  border-radius: 20px;
  /* 上 10px 右留给发送按钮 50px 下留给模式选择器 48px 左 16px */
  padding: 10px 50px 48px 16px;
  font-size: 16px;
  resize: none;
  min-height: 120px;
  max-height: 300px;
  outline: none;
  transition: border-color 0.3s;
  overflow-y: auto;
  scrollbar-width: none; /* Firefox */
  -ms-overflow-style: none; /* IE & Edge */
  background-color: #333;
  color: #fff;
  box-sizing: border-box;
}

/* 隐藏Webkit浏览器的滚动条 */
.input-box::-webkit-scrollbar {
  display: none;
}

.send-button {
  position: absolute;
  right: 12px;
  bottom: 12px;
  background-color: #ccc;
  color: #333;
  border: none;
  border-radius: 50%;
  width: 36px;
  height: 36px;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: all 0.3s;
  padding: 0;
  outline: none;
}

.send-button:not(:disabled) {
  background-color: white;
  color: #333;
}

.send-button:hover:not(:disabled) {
  background-color: #f0f0f0;
  transform: scale(1.05);
}

/* 暂停按钮样式 */
.send-button.stop-button {
  background-color: #e8e8e8;
  color: #333;
}

.send-button.stop-button:hover {
  background-color: #d9d9d9;
}

.typing-indicator {
  display: inline-block;
  animation: blink 0.7s infinite;
  margin-left: 2px;
}

/* 思考中样式 */
.thinking-text {
  color: #aaa;
  font-style: italic;
  display: inline-block;
  white-space: nowrap;
}

.thinking-dots {
  display: inline-block;
  width: 6em;
  vertical-align: bottom;
}

.thinking-dots::after {
  content: '......';
  display: inline-block;
  overflow: hidden;
  vertical-align: bottom;
  animation: thinking-dots 4s infinite steps(7);
}

@keyframes thinking-dots {
  0%   { width: 0; }
  100% { width: 3ch; }
}

@keyframes blink {
  0% { opacity: 0; }
  50% { opacity: 1; }
  100% { opacity: 0; }
}

/* 已暂停状态样式 */
.paused-text {
  font-style: italic;
}

/* 聊天区域底部暂停提示 */
.chat-paused-notice {
  text-align: center;
  padding: 4px 16px;
  color: #6d6d6d;
  font-size: 14px;
}

.input-box:disabled, .send-button:disabled {
  background-color: #ccc;
  cursor: not-allowed;
  opacity: 0.6;
}

.footer {
  text-align: center;
  font-size: 12px;
  color: #a3a3a3;
  padding: 0 0 8px 0;
  margin: 0;
}

/* 响应式设计 */
@media (max-width: 768px) {
  .message {
    max-width: 95%;
  }
  
  .message-content {
    font-size: 15px;
  }
  
  .chat-input {
    padding: 12px;
  }
  
  .input-box {
    padding: 8px 12px;
    padding-right: 50px;
  }

  .send-button {
    width: 32px;
    height: 32px;
    right: 8px;
    bottom: 12px;
  }
}

@media (max-width: 480px) {
  .avatar {
    width: 32px;
    height: 32px;
  }
  
  .message-bubble {
    padding: 10px;
  }
  
  .message-content {
    font-size: 14px;
  }
  
  .chat-input-container {
    padding: 12px;
  }
}

/* 新增：不同类型消息的样式 */
.ai-answer {
  animation: fadeIn 0.3s ease-in-out;
}

.ai-error {
  opacity: 0.7;
}

/* 内联工具调用样式*/
.tool-call {
  background-color: #000; /* 黑色背景 */
  color: #fff;
  font-size: 12px; /* 较小的字体 */
  font-family: SFMono-Regular, Consolas, 'Liberation Mono', Menlo, monospace;
  padding: 6px 8px;
  border-radius: 6px;
  display: block;
  margin: 4px 0;
  white-space: pre-wrap; /* 保留换行 */
}

/* 普通文本段落也保留换行 */
.text-seg {
  white-space: pre-wrap;
}

.text-seg pre {
  overflow: auto;
  padding: 8px;
  background: #222;
  color: #eaeaea;
  border-radius: 6px;
}

/* 连续消息气泡样式 */
.ai-message + .ai-message {
  margin-top: 4px;
}

.ai-message + .ai-message .avatar {
  visibility: hidden;
}

.ai-message + .ai-message .message-bubble {
  border-top-left-radius: 10px;
}

/* AI消息操作栏样式 */
.message-actions {
  display: flex;
  gap: 4px;
  margin-top: 4px;
  padding-left: 4px;
}

.action-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 4px 4px;
  background-color: #1a1a1a;
  border: none;
  border-radius: 4px;
  cursor: pointer;
  transition: all 0.2s;
  color: #a3a3a3;
  outline: none;
}

.action-btn:hover,
.action-btn:focus {
  background-color: #3f3f3f;
  border: none;
  outline: none;
  box-shadow: none;
}

/* 自定义tooltip */
.tooltip-wrapper {
  position: relative;
  display: inline-flex;
}

.tooltip-text {
  visibility: hidden;
  opacity: 0;
  position: absolute;
  bottom: calc(100% + 8px);
  left: 50%;
  transform: translateX(-50%);
  background-color: #333;
  color: #fff;
  padding: 4px 8px;
  border-radius: 4px;
  font-size: 12px;
  white-space: nowrap;
  transition: opacity 0.2s;
  z-index: 100;
  border: none;
}

.tooltip-text::after {
  content: '';
  position: absolute;
  top: 100%;
  left: 50%;
  transform: translateX(-50%);
  border: 4px solid transparent;
  border-top-color: #333;
}

.tooltip-wrapper:hover .tooltip-text {
  visibility: visible;
  opacity: 1;
}

/* 源按钮容器 */
.source-btn-wrapper {
  position: relative;
  display: inline-block;
}

/* 源按钮 */
.source-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 4px 4px;
  background-color: #1a1a1a;
  border-radius: 4px;
  cursor: pointer;
  transition: all 0.2s;
  color: #e1e1e1;
  font-size: 12px;
  font-weight: 500;
  outline: none;
  min-width: 24px;
}

.source-btn:hover {
  background-color: #bdbdbd;
  border-color: #757575;
  color: #212121;
}

/* 源下拉框 */
.source-dropdown {
  position: absolute;
  bottom: calc(100% + 8px);
  left: 0;
  min-width: 200px;
  max-width: 300px;
  background-color: #2a2a2a;
  border: 1px solid #3a3a3a;
  border-radius: 6px;
  box-shadow: 0 3px 12px rgba(0, 0, 0, 0.3);
  z-index: 1000;
  opacity: 0;
  visibility: hidden;
  transition: all 0.2s ease-in-out;
}

.source-btn-wrapper:hover .source-dropdown {
  opacity: 1;
  visibility: visible;
}

.source-dropdown-header {
  padding: 8px 12px;
  background-color: #333;
  border-bottom: 1px solid #3a3a3a;
  font-size: 12px;
  font-weight: 600;
  color: #fff;
  border-radius: 6px 6px 0 0;
}

.source-list {
  max-height: 200px;
  overflow-y: auto;
}

.source-item {
  padding: 10px 12px;
  display: flex;
  flex-direction: column;
  gap: 4px;
  border-bottom: 1px solid #3a3a3a;
  transition: background-color 0.2s;
}

.source-item:last-child {
  border-bottom: none;
}

.source-item:hover {
  background-color: #333;
}

.source-item-title {
  font-size: 13px;
  color: #fff;
  line-height: 1.4;
  word-break: break-word;
  max-width: 280px;
  overflow: hidden;
  text-overflow: ellipsis;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  line-clamp: 2;
}

.source-item-score {
  font-size: 11px;
  color: #aaa;
}

/* 用户消息操作栏样式 */
.user-actions {
  flex-direction: row;
  justify-content: flex-end;
  gap: 8px;
  padding-right: 4px;
}

/* 左下角模式选择器样式 */
.mode-selector {
  position: absolute;
  left: 12px;
  bottom: 18px;
  z-index: 120;
}

.mode-selector .custom-select {
  background-color: #333;
  color: #fff;
  border: 1px solid #3a3a3a;
  border-radius: 8px;
  padding: 2px 8px;
  font-size: 12px;
  cursor: pointer;
  transition: all 0.2s;
  display: flex;
  align-items: center;
  gap: 8px;
}

.mode-selector .dropdown-menu {
  position: absolute;
  left: 0;
  background-color: #2a2a2a;
  border: 1px solid #3a3a3a;
  border-radius: 8px;
  overflow: hidden;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.3);
  z-index: 1000;
  white-space: nowrap;
}

.mode-selector .dropdown-item {
  padding: 0px 22px 2px 6px;
  width: auto;
  font-size: 12px;
  cursor: pointer;
  display: flex;
  align-items: center;
  gap: 4px;
  color: #fff;
}

.mode-selector .dropdown-item.selected {
  background-color: #4a4a4a;
  color: #fff;
}

.mode-selector .checkmark {
  width: 8px;
  flex: 0 0 18px;
  text-align: center;
  color: #fff; /* 选中符号颜色为绿色 */
  font-weight: 600;
}

.mode-selector .dropdown-label {
  flex: 1;
}

.mode-selector .dropdown-icon {
  font-size: 14px;
  color: #888;
  transform: rotate(-90deg);
  transition: transform 0.25s ease;
}

.mode-selector .dropdown-icon.rotated {
  transform: rotate(90deg);
}

/* RAG配置按钮 */
.rag-config-button {
  position: absolute;
  left: 12px;
  bottom: 60px;
  width: 32px;
  height: 32px;
  background-color: #333;
  border: 1px solid #3a3a3a;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: all 0.2s;
  color: #888;
  z-index: 120;
}

.rag-config-button:hover {
  background-color: #444;
  color: #fff;
  border-color: #555;
}

/* RAG配置面板 */
.rag-config-panel {
  position: absolute;
  bottom: 170px;
  right: 20px;
  width: 320px;
  background-color: #2a2a2a;
  border: 1px solid #3a3a3a;
  border-radius: 12px;
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.4);
  z-index: 1000;
  overflow: hidden;
}

.rag-config-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 12px 16px;
  background-color: #333;
  border-bottom: 1px solid #3a3a3a;
  font-size: 14px;
  font-weight: 600;
  color: #fff;
}

.close-btn {
  background: none;
  border: none;
  color: #888;
  font-size: 24px;
  cursor: pointer;
  padding: 0;
  width: 24px;
  height: 24px;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: color 0.2s;
}

.close-btn:hover {
  color: #fff;
}

.rag-config-content {
  padding: 16px;
}

.config-item {
  margin-bottom: 16px;
}

.config-item:last-child {
  margin-bottom: 0;
}

.config-item label {
  display: block;
  font-size: 13px;
  color: #ccc;
  margin-bottom: 6px;
}

.config-input {
  width: 100%;
  padding: 8px 12px;
  background-color: #333;
  border: 1px solid #3a3a3a;
  border-radius: 6px;
  color: #fff;
  font-size: 13px;
  outline: none;
  transition: border-color 0.2s;
}

.config-input:focus {
  border-color: #555;
}

.checkbox-item label {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  font-size: 13px;
  color: #ccc;
}

.checkbox-item input[type="checkbox"] {
  width: 16px;
  height: 16px;
  cursor: pointer;
}

@keyframes fadeIn {
  from {
    opacity: 0;
    transform: translateY(10px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}
</style> 