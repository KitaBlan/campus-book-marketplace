<template>
  <div class="chat-view page-container">
    <div class="chat-container">
      <div class="chat-list-panel" :class="{ 'hide-on-mobile': selectedConversation }">
        <div class="chat-list-header">
          <h3>消息</h3>
        </div>
        <ChatList :conversations="chatStore.conversations" :activeUserId="chatStore.currentUserId" @select="handleSelectConversation" />
      </div>

      <div class="chat-window-panel" :class="{ 'show-on-mobile': selectedConversation, 'hide-on-mobile': !selectedConversation }">
        <div v-if="!chatStore.currentUserId" class="no-chat-selected">
          <div class="no-chat-icon">
            <svg viewBox="0 0 64 64" fill="none" width="64" height="64">
              <circle cx="32" cy="32" r="30" stroke="#e2e8f0" stroke-width="2"/>
              <path d="M20 28h24M20 36h16" stroke="#e2e8f0" stroke-width="2" stroke-linecap="round"/>
            </svg>
          </div>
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
import { ArrowLeft } from '@element-plus/icons-vue'
import ChatList from '@/components/ChatList.vue'
import ChatWindow from '@/components/ChatWindow.vue'
import { useChatStore } from '@/stores/chat'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const chatStore = useChatStore()

const selectedConversation = ref(null)
const selectedUser = ref(null)

onMounted(async () => {
  await chatStore.fetchConversations()
  if (route.params.userId) {
    const userId = Number(route.params.userId)
    chatStore.currentUserId = userId
    selectedConversation.value = { userId }
    const conv = chatStore.conversations.find(c => c.userId === userId)
    if (conv) {
      selectedUser.value = { id: conv.userId, nickname: conv.nickname, username: conv.username, avatar: conv.avatar }
    }
  }
})

watch(() => route.params.userId, (newUserId) => {
  if (newUserId) { chatStore.currentUserId = Number(newUserId); selectedConversation.value = { userId: newUserId } }
})

function handleSelectConversation(conv) {
  selectedConversation.value = conv
  selectedUser.value = { id: conv.userId, nickname: conv.nickname, username: conv.username, avatar: conv.avatar }
  router.push(`/chat/${conv.userId}`)
}

function backToList() { selectedConversation.value = null; chatStore.resetCurrentMessages(); router.push('/chat') }
</script>

<style scoped lang="scss">
.chat-view {
  height: calc(100vh - 140px);
  padding-top: 0; padding-bottom: 0;
  max-width: 1100px;
}

.chat-container {
  display: flex;
  height: 100%;
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  overflow: hidden;
  box-shadow: var(--shadow-md);
  border: 1px solid var(--border-color);
}

.chat-list-panel {
  width: 320px;
  border-right: 1px solid var(--border-color);
  display: flex;
  flex-direction: column;
  flex-shrink: 0;
}

.chat-list-header {
  padding: 20px 20px 16px;
  border-bottom: 1px solid var(--border-color);

  h3 { font-size: 18px; font-weight: 700; margin: 0; }
}

.chat-window-panel { flex: 1; display: flex; flex-direction: column; position: relative; }

.no-chat-selected {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: var(--text-secondary);
  gap: 16px;

  .no-chat-icon { opacity: 0.5; }

  p { font-size: 15px; color: var(--text-secondary); }
}

.mobile-back { padding: 8px 12px; border-bottom: 1px solid var(--border-color); }

@media screen and (max-width: 768px) {
  .chat-view { height: calc(100vh - 120px); }
  .chat-list-panel { width: 100%; }
  .hide-on-mobile { display: none; }
  .show-on-mobile { display: flex; width: 100%; }
  .chat-container { border-radius: 0; }
}

@media screen and (min-width: 769px) {
  .show-on-mobile { display: flex; }
  .hide-desktop { display: none !important; }
}
</style>
