<template>
  <div class="chat-view page-container">
    <div class="chat-container">
      <!-- Conversation List (Left Panel) -->
      <div class="chat-list-panel" :class="{ 'hide-on-mobile': selectedConversation }">
        <div class="chat-list-header">
          <h3>消息</h3>
        </div>
        <ChatList
          :conversations="chatStore.conversations"
          :activeUserId="chatStore.currentUserId"
          @select="handleSelectConversation"
        />
      </div>

      <!-- Chat Window (Right Panel) -->
      <div
        class="chat-window-panel"
        :class="{ 'show-on-mobile': selectedConversation, 'hide-on-mobile': !selectedConversation }"
      >
        <div v-if="!chatStore.currentUserId" class="no-chat-selected">
          <el-icon :size="60"><ChatDotSquare /></el-icon>
          <p>选择一个对话开始聊天</p>
        </div>
        <template v-else>
          <div class="mobile-back hide-desktop">
            <el-button text @click="backToList" :icon="ArrowLeft">返回</el-button>
          </div>
          <ChatWindow :userId="chatStore.currentUserId" :otherUser="selectedUser" />
        </template>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ChatDotSquare, ArrowLeft } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import ChatList from '@/components/ChatList.vue'
import ChatWindow from '@/components/ChatWindow.vue'
import { useChatStore } from '@/stores/chat'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const chatStore = useChatStore()
const userStore = useUserStore()

const selectedConversation = ref(null)
const selectedUser = ref(null)

// If route has userId param, set it as current
onMounted(() => {
  chatStore.fetchConversations()
  if (route.params.userId) {
    chatStore.currentUserId = Number(route.params.userId)
    selectedConversation.value = { userId: route.params.userId }
  }
})

watch(() => route.params.userId, (newUserId) => {
  if (newUserId) {
    chatStore.currentUserId = Number(newUserId)
    selectedConversation.value = { userId: newUserId }
  }
})

function handleSelectConversation(conv) {
  selectedConversation.value = conv
  selectedUser.value = {
    id: conv.userId,
    nickname: conv.nickname,
    username: conv.username,
    avatar: conv.avatar
  }
  router.push(`/chat/${conv.userId}`)
}

function backToList() {
  selectedConversation.value = null
  chatStore.resetCurrentMessages()
  router.push('/chat')
}
</script>

<style scoped lang="scss">
.chat-view {
  height: calc(100vh - 140px);
  padding-top: 0;
  padding-bottom: 0;
  max-width: 1100px;
}

.chat-container {
  display: flex;
  height: 100%;
  background: #fff;
  border-radius: 8px;
  overflow: hidden;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06);
}

.chat-list-panel {
  width: 320px;
  border-right: 1px solid var(--border-color);
  display: flex;
  flex-direction: column;
  flex-shrink: 0;
}

.chat-list-header {
  padding: 16px;
  border-bottom: 1px solid var(--border-color);

  h3 {
    font-size: 16px;
    font-weight: 600;
    margin: 0;
  }
}

.chat-window-panel {
  flex: 1;
  display: flex;
  flex-direction: column;
  position: relative;
}

.no-chat-selected {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: var(--text-secondary);
  gap: 12px;

  p {
    font-size: 15px;
    color: var(--text-secondary);
  }
}

.mobile-back {
  padding: 8px 12px;
  border-bottom: 1px solid var(--border-color);
}

@media screen and (max-width: 768px) {
  .chat-view {
    height: calc(100vh - 120px);
  }

  .chat-list-panel {
    width: 100%;
  }

  .hide-on-mobile {
    display: none;
  }

  .show-on-mobile {
    display: flex;
    width: 100%;
  }

  .chat-container {
    border-radius: 0;
  }
}

@media screen and (min-width: 769px) {
  .show-on-mobile {
    display: flex;
  }

  .hide-desktop {
    display: none !important;
  }
}
</style>
