<template>
  <div class="chat-list">
    <div
      v-for="conv in conversations"
      :key="conv.userId"
      class="chat-item"
      :class="{ active: activeUserId === conv.userId }"
      @click="handleSelect(conv)"
    >
      <el-badge :value="conv.unreadCount || 0" :hidden="!conv.unreadCount" class="avatar-badge">
        <el-avatar :size="44" :src="conv.avatar || ''">{{ conv.nickname?.charAt(0) || '?' }}</el-avatar>
      </el-badge>
      <div class="chat-info">
        <div class="chat-top">
          <span class="chat-name">{{ conv.nickname || conv.username || '用户' }}</span>
          <span class="chat-time">{{ formatTime(conv.lastMessageTime) }}</span>
        </div>
        <div class="chat-preview">{{ conv.lastMessage || '暂无消息' }}</div>
      </div>
    </div>
    <div v-if="conversations.length === 0" class="empty-list">
      暂无聊天记录
    </div>
  </div>
</template>

<script setup>
defineProps({
  conversations: {
    type: Array,
    default: () => []
  },
  activeUserId: {
    type: [Number, String],
    default: null
  }
})

const emit = defineEmits(['select'])

function handleSelect(conv) {
  emit('select', conv)
}

function formatTime(timeStr) {
  if (!timeStr) return ''
  const date = new Date(timeStr)
  const now = new Date()
  const diff = now - date
  const minutes = Math.floor(diff / 60000)
  const hours = Math.floor(diff / 3600000)
  const days = Math.floor(diff / 86400000)

  if (minutes < 1) return '刚刚'
  if (minutes < 60) return `${minutes}分钟前`
  if (hours < 24) return `${hours}小时前`
  if (days < 7) return `${days}天前`
  return date.toLocaleDateString('zh-CN', { month: '2-digit', day: '2-digit' })
}
</script>

<style scoped lang="scss">
.chat-list {
  height: 100%;
  overflow-y: auto;
}

.chat-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 16px;
  cursor: pointer;
  transition: background 0.2s;
  border-bottom: 1px solid #f5f5f5;

  &:hover {
    background: #f5f7fa;
  }

  &.active {
    background: #ecf5ff;
  }
}

.avatar-badge {
  flex-shrink: 0;
}

.chat-info {
  flex: 1;
  min-width: 0;
}

.chat-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 4px;
}

.chat-name {
  font-size: 14px;
  font-weight: 500;
  color: var(--text-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.chat-time {
  font-size: 12px;
  color: var(--text-secondary);
  flex-shrink: 0;
}

.chat-preview {
  font-size: 13px;
  color: var(--text-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.empty-list {
  text-align: center;
  padding: 40px 20px;
  color: var(--text-secondary);
  font-size: 14px;
}
</style>
