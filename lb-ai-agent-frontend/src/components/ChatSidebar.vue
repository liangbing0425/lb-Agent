<template>
  <div class="chat-sidebar">
    <!-- 顶部操作栏 -->
    <div class="sidebar-actions">
      <button class="action-btn" @click="goToHome" data-tooltip="主页">
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
          <path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"></path>
          <polyline points="9 22 9 12 15 12 15 22"></polyline>
        </svg>
      </button>
      <button class="action-btn" @click="createNewChat" data-tooltip="新建对话">
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
          <path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"></path>
          <path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"></path>
        </svg>
      </button>
      <button class="action-btn" @click="createTempChat" data-tooltip="临时对话">
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
          <circle cx="12" cy="12" r="10"></circle>
          <path d="M12 6v6l4 2"></path>
        </svg>
      </button>
    </div>

    <!-- 搜索框 -->
    <div class="search-container">
      <div class="search-box">
        <svg class="search-icon" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
          <circle cx="11" cy="11" r="8"></circle>
          <line x1="21" y1="21" x2="16.65" y2="16.65"></line>
        </svg>
        <input
          v-model="searchQuery"
          type="text"
          placeholder="搜索"
          class="search-input"
        />
      </div>
    </div>

    <!-- 对话记录列表 -->
    <div class="chat-history">
      <div
        v-for="chat in filteredChats"
        :key="chat.id"
        class="chat-item"
        :class="{ active: currentChatId === chat.id }"
        @click="selectChat(chat.id)"
      >
        <div class="chat-title">{{ chat.title }}</div>
        <div class="chat-time">{{ formatTime(chat.time) }}</div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRouter } from 'vue-router'

const props = defineProps({
  currentChatId: {
    type: String,
    default: ''
  }
})

const emit = defineEmits(['new-chat', 'temp-chat', 'select-chat'])

const router = useRouter()
const searchQuery = ref('')

// 模拟对话记录数据
const chatHistory = ref([
  { id: 'guest_1', title: '关于人工智能的讨论', time: Date.now() - 3600000 },
  { id: 'guest_2', title: '情景问题回复', time: Date.now() - 7200000 },
  { id: 'guest_3', title: '请假条', time: Date.now() - 86400000 },
  { id: 'guest_4', title: '谈判技巧', time: Date.now() - 172800000 },
])

// 过滤对话记录
const filteredChats = computed(() => {
  if (!searchQuery.value.trim()) {
    return chatHistory.value
  }
  const query = searchQuery.value.toLowerCase()
  return chatHistory.value.filter(chat =>
    chat.title.toLowerCase().includes(query)
  )
})

// 返回主页
const goToHome = () => {
  router.push('/')
}

// 创建新对话
const createNewChat = () => {
  emit('new-chat')
}

// 创建临时对话
const createTempChat = () => {
  emit('temp-chat')
}

// 选择对话
const selectChat = (chatId) => {
  emit('select-chat', chatId)
}

// 格式化时间
const formatTime = (timestamp) => {
  const date = new Date(timestamp)
  const now = new Date()
  const diff = now - date

  if (diff < 60000) {
    return '刚刚'
  } else if (diff < 3600000) {
    return `${Math.floor(diff / 60000)}分钟前`
  } else if (diff < 86400000) {
    return `${Math.floor(diff / 3600000)}小时前`
  } else {
    return date.toLocaleDateString('zh-CN', { month: 'short', day: 'numeric' })
  }
}
</script>

<style scoped>
.chat-sidebar {
  width: 260px;
  height: 100vh;
  min-height: 500px;
  background-color: #2a2a2a;
  border-right: 1px solid #3a3a3a;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  position: relative;
  z-index: 5;
}

/* 顶部操作栏 */
.sidebar-actions {
  display: flex;
  gap: 8px;
  padding: 4px 16px 8px 16px;
}

.action-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 4px 4px;
  background-color: #2a2a2a;
  border: none;
  border-radius: 8px;
  color: #fff;
  cursor: pointer;
  transition: all 0.2s;
  outline: none;
}

.action-btn:hover {
  background-color: #404040;
}

.action-btn svg {
  flex-shrink: 0;
}

.action-btn[data-tooltip] {
  position: relative;
}

.action-btn[data-tooltip]::after {
  content: attr(data-tooltip);
  position: absolute;
  bottom: -30px;
  left: 50%;
  transform: translateX(-50%);
  background-color: rgba(0, 0, 0, 0.75);
  color: #fff;
  padding: 4px 8px;
  border-radius: 4px;
  font-size: 12px;
  white-space: nowrap;
  opacity: 0;
  visibility: hidden;
  transition: opacity 0.2s, visibility 0.2s;
  pointer-events: none;
  z-index: 1000;
}

.action-btn[data-tooltip]:hover::after {
  opacity: 1;
  visibility: visible;
}

/* 搜索容器 */
.search-container {
  padding: 2px 16px;
}

.search-box {
  display: flex;
  align-items: center;
  background-color: #333;
  border: 1px solid #3a3a3a;
  border-radius: 8px;
  padding: 8px 12px;
  transition: all 0.2s;
}

.search-box:focus-within {
  border-color: #505050;
  background-color: #404040;
}

.search-icon {
  color: #888;
  margin-right: 8px;
  flex-shrink: 0;
}

.search-input {
  flex: 1;
  border: none;
  background: transparent;
  color: #fff;
  font-size: 14px;
  outline: none;
}

.search-input::placeholder {
  color: #666;
}

/* 对话记录列表 */
.chat-history {
  flex: 1;
  overflow-y: auto;
  padding: 8px;
  scrollbar-width: none; /* Firefox */
  -ms-overflow-style: none; /* IE & Edge */
}

/* 隐藏Webkit浏览器的滚动条 */
.chat-history::-webkit-scrollbar {
  display: none;
}

.chat-item {
  padding: 12px;
  border-radius: 8px;
  cursor: pointer;
  transition: all 0.2s;
  margin-bottom: 4px;
}

.chat-item:hover {
  background-color: #333;
}

.chat-item.active {
  background-color: #404040;
  border: 1px solid #505050;
}

.chat-title {
  font-size: 14px;
  color: #fff;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  margin-bottom: 4px;
}

.chat-time {
  font-size: 12px;
  color: #888;
}

/* 响应式设计 */
@media (max-width: 768px) {
  .chat-sidebar {
    width: 220px;
  }

  .sidebar-actions {
    padding: 12px;
  }

  .action-btn {
    padding: 8px;
  }
}

@media (max-width: 480px) {
  .chat-sidebar {
    width: 180px;
  }
}
</style>
