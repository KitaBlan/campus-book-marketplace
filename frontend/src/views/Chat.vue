<template>
  <div class="page chat-page">
    <div class="chat-shell card">
      <aside class="conversations">
        <div class="conv-head">
          <h3>{{ t('chat.title') }}</h3>
          <span :class="['conn', { on: connected }]">{{ connected ? t('chat.connected') : t('chat.connecting') }}</span>
        </div>
        <div class="conv-list">
          <div v-for="c in conversations" :key="c.peerId" :class="['conv-item', { active: c.peerId === peerId }]"
            @click="selectPeer(c.peerId)">
            <div class="avatar">
              <img v-if="c.peerAvatar" :src="c.peerAvatar" alt="" />
              <span v-else>{{ (c.peerName || t('common.classmate'))[0] }}</span>
              <i v-if="c.unreadCount > 0" class="dot">{{ c.unreadCount }}</i>
            </div>
            <div class="conv-body">
              <div class="conv-top">
                <strong>{{ c.peerName }}</strong>
                <time>{{ shortTime(c.lastTime) }}</time>
              </div>
              <p class="line-1">{{ c.lastMessage }}</p>
            </div>
          </div>
          <el-empty v-if="!conversations.length" :description="t('chat.noConversations')" :image-size="70" />
        </div>
      </aside>

      <section class="chat-main">
        <template v-if="peerId">
          <div class="chat-head">
            <div>
              <strong>{{ peerName }}</strong>
              <span class="sub">{{ t('chat.chatWith', { name: peerName }) }}</span>
            </div>
            <el-button text @click="$router.push('/books')">{{ t('chat.keepBrowsing') }}</el-button>
          </div>

          <div class="message-area" ref="messageArea">
            <div v-for="m in messages" :key="m.id || m.tempId" :class="['msg-row', { mine: m.fromId === myId }]">
              <div class="bubble">
                <p>{{ m.content }}</p>
                <time>{{ shortTime(m.createdAt) }}</time>
              </div>
            </div>
            <div v-if="!messages.length" class="empty-chat">{{ t('chat.emptyChat') }}</div>
          </div>

          <div class="composer">
            <el-input v-model="draft" type="textarea" :autosize="{ minRows: 2, maxRows: 4 }" maxlength="2000"
              show-word-limit :placeholder="t('chat.placeholder')" @keydown="onKeydown" />
            <div class="composer-foot">
              <span class="tip">{{ t('chat.tip') }}</span>
              <el-button type="primary" :disabled="!draft.trim()" @click="send">{{ t('chat.send') }}</el-button>
            </div>
          </div>
        </template>
        <div v-else class="no-chat">
          <el-icon :size="58"><ChatDotRound /></el-icon>
          <h3>{{ t('chat.selectConversation') }}</h3>
          <p>{{ t('chat.selectHint') }}</p>
          <el-button type="primary" plain @click="$router.push('/books')">{{ t('chat.findBooks') }}</el-button>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import api from '@/api'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const { t } = useI18n()
const store = useUserStore()
const conversations = ref([])
const messages = ref([])
const peerId = ref(route.query.peer ? Number(route.query.peer) : null)
const peerName = ref('')
const draft = ref('')
const connected = ref(false)
const messageArea = ref(null)
let ws = null
let reconnectTimer = null
let closedByUser = false
let tempId = 0

const myId = computed(() => store.user?.id)

function wsUrl() {
  const proto = location.protocol === 'https:' ? 'wss' : 'ws'
  return `${proto}://${location.host}/ws/chat`
}

function connect() {
  if (ws && (ws.readyState === WebSocket.OPEN || ws.readyState === WebSocket.CONNECTING)) return
  ws = new WebSocket(wsUrl())
  ws.onopen = () => {
    ws.send(JSON.stringify({ type: 'auth', token: store.token }))
  }
  ws.onmessage = (event) => {
    let data
    try {
      data = JSON.parse(event.data)
    } catch (e) {
      return
    }
    if (data.type === 'auth_ok') {
      connected.value = true
    } else if (data.type === 'chat') {
      if (data.fromId === peerId.value) {
        messages.value.push({ ...data, id: data.id || `tmp-${tempId++}` })
        scrollBottom()
      }
      loadConversations()
    } else if (data.type === 'error') {
      ElMessage.error(data.message || t('chat.sendFailed'))
    }
  }
  ws.onclose = () => {
    connected.value = false
    if (!closedByUser) {
      reconnectTimer = setTimeout(connect, 3000)
    }
  }
  ws.onerror = () => {
    connected.value = false
  }
}

async function loadConversations() {
  try {
    conversations.value = await api.conversations()
  } catch (e) {}
}

async function selectPeer(id) {
  peerId.value = id
  const conv = conversations.value.find((c) => c.peerId === id)
  peerName.value = conv?.peerName || ''
  if (conv) conv.unreadCount = 0
  await loadMessages()
}

async function loadMessages() {
  if (!peerId.value) return
  messages.value = await api.messages(peerId.value)
  if (!peerName.value) {
    try {
      const user = await api.publicUser(peerId.value)
      peerName.value = user.nickname || user.username
    } catch (e) {
      peerName.value = t('chat.peerFallback', { id: peerId.value })
    }
  }
  scrollBottom()
  loadConversations()
}

function send() {
  const content = draft.value.trim()
  if (!content) return
  if (!ws || ws.readyState !== WebSocket.OPEN || !connected.value) {
    ElMessage.warning(t('chat.notConnected'))
    return
  }
  ws.send(JSON.stringify({ type: 'chat', toId: peerId.value, content }))
  messages.value.push({
    id: `local-${tempId++}`,
    fromId: myId.value,
    toId: peerId.value,
    content,
    createdAt: new Date().toISOString()
  })
  draft.value = ''
  scrollBottom()
}

function onKeydown(e) {
  if (e.key === 'Enter' && !e.shiftKey) {
    e.preventDefault()
    send()
  }
}

function scrollBottom() {
  nextTick(() => {
    if (messageArea.value) {
      messageArea.value.scrollTop = messageArea.value.scrollHeight
    }
  })
}

function shortTime(v) {
  if (!v) return ''
  const raw = String(v)
  // 带时区标记的时间（如本地发送消息时的 toISOString）先转成本地时间再展示；
  // 后端接口返回的本地时间字符串没有时区标记，按原样截取。
  if (/(Z|[+-]\d{2}:?\d{2})$/.test(raw)) {
    const date = new Date(raw)
    if (!Number.isNaN(date.getTime())) {
      const pad = (n) => String(n).padStart(2, '0')
      return `${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
    }
  }
  return raw.replace('T', ' ').slice(5, 16)
}

onMounted(async () => {
  await loadConversations()
  if (peerId.value) await selectPeer(peerId.value)
  connect()
})

onBeforeUnmount(() => {
  closedByUser = true
  clearTimeout(reconnectTimer)
  if (ws) ws.close()
})
</script>

<style scoped>
.chat-page {
  padding-top: 22px;
}

.chat-shell {
  display: flex;
  height: 680px;
  overflow: hidden;
}

.conversations {
  width: 300px;
  border-right: 1px solid var(--line);
  display: flex;
  flex-direction: column;
  flex-shrink: 0;
  background: #fbfaf6;
}

.conv-head {
  padding: 18px 20px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  border-bottom: 1px solid var(--line);
}

.conv-head h3 {
  font-size: 17px;
}

.conn {
  font-size: 11px;
  color: #a5afb4;
}

.conn.on {
  color: #4f8a5b;
}

.conn.on::before {
  content: '';
  display: inline-block;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #4f8a5b;
  margin-right: 5px;
  vertical-align: middle;
}

.conv-list {
  flex: 1;
  overflow: auto;
}

.conv-item {
  display: flex;
  gap: 12px;
  padding: 14px 18px;
  cursor: pointer;
  border-bottom: 1px solid #f0ede4;
  transition: background 0.2s;
}

.conv-item:hover,
.conv-item.active {
  background: #f2efe6;
}

.avatar {
  position: relative;
  width: 42px;
  height: 42px;
  border-radius: 50%;
  background: linear-gradient(135deg, var(--brand), var(--brand-light));
  color: #fff;
  display: grid;
  place-items: center;
  font-weight: 700;
  flex-shrink: 0;
}

.avatar img {
  width: 100%;
  height: 100%;
  border-radius: 50%;
  object-fit: cover;
}

.dot {
  position: absolute;
  top: -4px;
  right: -4px;
  min-width: 18px;
  height: 18px;
  border-radius: 999px;
  background: #c0504d;
  color: #fff;
  font-size: 10px;
  font-style: normal;
  display: grid;
  place-items: center;
  padding: 0 5px;
}

.conv-body {
  flex: 1;
  min-width: 0;
}

.conv-top {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  align-items: baseline;
}

.conv-top strong {
  font-size: 14px;
}

.conv-top time {
  font-size: 10px;
  color: #9aa7ae;
  flex-shrink: 0;
}

.conv-body p {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--muted);
}

.chat-main {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.chat-head {
  padding: 14px 22px;
  border-bottom: 1px solid var(--line);
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
}

.chat-head strong {
  font-size: 16px;
  display: block;
}

.chat-head .sub {
  font-size: 11px;
  color: var(--muted);
}

.message-area {
  flex: 1;
  overflow-y: auto;
  padding: 22px;
  background: #f7f5ef;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.msg-row {
  display: flex;
  justify-content: flex-start;
}

.msg-row.mine {
  justify-content: flex-end;
}

.bubble {
  max-width: 66%;
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 4px 14px 14px 14px;
  padding: 10px 14px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.03);
}

.msg-row.mine .bubble {
  background: var(--brand);
  border-color: var(--brand);
  color: #fff;
  border-radius: 14px 4px 14px 14px;
}

.bubble p {
  margin: 0;
  font-size: 13px;
  line-height: 1.8;
  white-space: pre-wrap;
  word-break: break-word;
}

.bubble time {
  display: block;
  margin-top: 4px;
  font-size: 10px;
  color: #9aa7ae;
  text-align: right;
}

.msg-row.mine .bubble time {
  color: rgba(255, 255, 255, 0.7);
}

.empty-chat {
  margin: auto;
  color: #a5afb4;
  font-size: 13px;
}

.composer {
  padding: 14px 18px 16px;
  border-top: 1px solid var(--line);
  background: #fff;
}

.composer :deep(.el-textarea__inner) {
  border-radius: 12px;
  background: #faf8f2;
  box-shadow: none;
  border: 1px solid var(--line);
}

.composer-foot {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 10px;
  gap: 12px;
}

.composer-foot .tip {
  font-size: 11px;
  color: #9aa7ae;
}

.no-chat {
  margin: auto;
  text-align: center;
  color: #a5afb4;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
}

.no-chat h3 {
  color: #5a666e;
  font-size: 17px;
}

.no-chat p {
  margin: 0;
  font-size: 12px;
}

@media (max-width: 800px) {
  .conversations {
    width: 100px;
  }
  .conv-body,
  .conv-head h3 {
    display: none;
  }
  .chat-shell {
    height: 600px;
  }
}
</style>
