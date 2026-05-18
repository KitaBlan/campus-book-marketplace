import { defineStore } from 'pinia'
import { ref } from 'vue'
import { getConversations, getMessages, sendMessage as sendMsgApi } from '@/api/chat'
import wsManager from '@/utils/websocket'

function getMyId() {
  try {
    return JSON.parse(localStorage.getItem('userInfo') || '{}').id
  } catch { return null }
}

export const useChatStore = defineStore('chat', () => {
  const conversations = ref([])
  const currentUserId = ref(null)
  const currentMessages = ref([])
  const unreadCount = ref(0)
  let tempMsgId = 0

  async function fetchConversations() {
    try {
      const res = await getConversations()
      conversations.value = res.data || []
      unreadCount.value = conversations.value.reduce((sum, c) => sum + (c.unreadCount || 0), 0)
    } catch (e) {
      console.error('Failed to fetch conversations:', e)
    }
  }

  async function fetchMessages(userId) {
    try {
      currentUserId.value = userId
      const res = await getMessages(userId)
      currentMessages.value = res.data || []
      return res.data
    } catch (e) {
      console.error('Failed to fetch messages:', e)
      return []
    }
  }

  async function sendMessage(toId, content) {
    const myId = getMyId()
    const sent = wsManager.send(toId, content)
    if (!sent) {
      // Fallback to HTTP if WebSocket not connected
      try {
        await sendMsgApi({ toId, content })
        if (currentUserId.value) await fetchMessages(currentUserId.value)
      } catch (e) { console.error('Send failed:', e) }
      return
    }
    currentMessages.value.push({
      fromId: myId, toId, content,
      createTime: new Date().toISOString(),
      id: 'temp_' + (++tempMsgId)
    })
  }

  function appendMessage(msg) {
    // Don't add duplicate (our own message already added via optimistic update)
    const myId = getMyId()
    if (msg.fromId === myId) return
    // Only add if it's from the current conversation
    if (msg.fromId === currentUserId.value) {
      currentMessages.value.push(msg)
    }
  }

  function incrementUnread() {
    unreadCount.value++
  }

  function resetCurrentMessages() {
    currentMessages.value = []
    currentUserId.value = null
  }

  return {
    conversations, currentUserId, currentMessages, unreadCount,
    fetchConversations, fetchMessages, sendMessage,
    appendMessage, incrementUnread, resetCurrentMessages
  }
})
