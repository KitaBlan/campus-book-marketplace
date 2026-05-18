<template>
  <div class="chat-window">
    <div class="chat-header" v-if="otherUser">
      <el-avatar :size="36" :src="otherUser.avatar || ''">{{ otherUser.nickname?.charAt(0) || '?' }}</el-avatar>
      <span class="other-name">{{ otherUser.nickname || otherUser.username || '用户' }}</span>
    </div>
    <div class="chat-header" v-else>
      <span class="other-name">加载中...</span>
    </div>

    <div class="messages-area" ref="messagesRef">
      <div v-if="loading" class="loading-text">加载消息中...</div>
      <div v-else-if="chatStore.currentMessages.length === 0" class="empty-text">
        暂无消息，发送第一条消息开始聊天吧
      </div>
      <div
        v-for="msg in chatStore.currentMessages"
        :key="msg.id || msg.timestamp"
        class="message-item"
        :class="{ 'message-own': msg.fromId === currentUserId, 'message-other': msg.fromId !== currentUserId }"
      >
        <el-avatar :size="32" class="msg-avatar">
          {{ msg.fromId === currentUserId ? '我' : (otherUser?.nickname?.charAt(0) || '?') }}
        </el-avatar>
        <div class="msg-content-wrapper">
          <div class="msg-bubble">{{ msg.content }}</div>
          <div class="msg-time">{{ formatTime(msg.createTime || msg.timestamp) }}</div>
        </div>
      </div>
    </div>

    <div class="input-area">
      <el-input
        v-model="inputText"
        type="textarea"
        :rows="2"
        placeholder="输入消息..."
        resize="none"
        @keyup.enter.prevent="sendMessage"
      />
      <el-button type="primary" @click="sendMessage" :disabled="!inputText.trim()" class="send-btn">
        发送
      </el-button>
    </div>
  </div>
</template>

<script setup>
import { ref, watch, nextTick, onMounted, computed } from 'vue'
import { useChatStore } from '@/stores/chat'
import { useUserStore } from '@/stores/user'

const props = defineProps({
  userId: [Number, String],
  otherUser: {
    type: Object,
    default: null
  }
})

const chatStore = useChatStore()
const userStore = useUserStore()

const inputText = ref('')
const messagesRef = ref(null)
const loading = ref(false)

const currentUserId = computed(() => userStore.userInfo?.id)

onMounted(() => {
  if (props.userId) {
    loadMessages()
  }
})

watch(() => props.userId, (newVal) => {
  if (newVal) {
    loadMessages()
  }
})

async function loadMessages() {
  loading.value = true
  try {
    await chatStore.fetchMessages(props.userId)
    await nextTick()
    scrollToBottom()
  } finally {
    loading.value = false
  }
}

async function sendMessage() {
  const content = inputText.value.trim()
  if (!content || !props.userId) return

  try {
    await chatStore.sendMessage(props.userId, content)
    inputText.value = ''
    await nextTick()
    scrollToBottom()
  } catch (e) {
    console.error('Send message failed:', e)
  }
}

function scrollToBottom() {
  if (messagesRef.value) {
    messagesRef.value.scrollTop = messagesRef.value.scrollHeight
  }
}

function formatTime(timeStr) {
  if (!timeStr) return ''
  const date = new Date(timeStr)
  const now = new Date()
  const isToday = date.toDateString() === now.toDateString()
  if (isToday) {
    return date.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
  }
  return date.toLocaleDateString('zh-CN', { month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' })
}

defineExpose({ scrollToBottom })
</script>

<style scoped lang="scss">
.chat-window {
  display: flex;
  flex-direction: column;
  height: 100%;
  background: #fff;
}

.chat-header {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 14px 16px;
  border-bottom: 1px solid var(--border-color);
  background: #fafafa;

  .other-name {
    font-size: 15px;
    font-weight: 600;
    color: var(--text-primary);
  }
}

.messages-area {
  flex: 1;
  overflow-y: auto;
  padding: 16px;
  background: #f5f7fa;
}

.loading-text,
.empty-text {
  text-align: center;
  padding: 40px 20px;
  color: var(--text-secondary);
  font-size: 14px;
}

.message-item {
  display: flex;
  gap: 10px;
  margin-bottom: 16px;
  align-items: flex-start;
}

.message-own {
  flex-direction: row-reverse;

  .msg-bubble {
    background: var(--primary-color);
    color: #fff;
    border-radius: 12px 12px 2px 12px;
  }

  .msg-time {
    text-align: right;
  }
}

.message-other {
  .msg-bubble {
    background: #fff;
    color: var(--text-primary);
    border-radius: 12px 12px 12px 2px;
    border: 1px solid var(--border-color);
  }
}

.msg-avatar {
  flex-shrink: 0;
}

.msg-content-wrapper {
  max-width: 70%;
}

.msg-bubble {
  padding: 10px 14px;
  font-size: 14px;
  line-height: 1.5;
  word-break: break-word;
}

.msg-time {
  font-size: 11px;
  color: var(--text-secondary);
  margin-top: 4px;
}

.input-area {
  padding: 12px 16px;
  border-top: 1px solid var(--border-color);
  display: flex;
  gap: 10px;
  align-items: flex-end;

  .send-btn {
    flex-shrink: 0;
  }
}
</style>
