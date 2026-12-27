<template>
  <div class="page notice-page">
    <div class="head-row">
      <div>
        <h1 class="page-title serif">{{ t('notifications.title') }}</h1>
        <p class="page-sub">{{ t('notifications.sub') }}</p>
      </div>
      <el-button :disabled="!unread" @click="readAll">{{ t('notifications.readAll') }}</el-button>
    </div>

    <div class="card notice-list" v-loading="loading">
      <div v-for="n in list" :key="n.id" :class="['notice-item', { unread: n.isRead === 0 }]" @click="open(n)">
        <div :class="['icon', n.type]">
          <el-icon><component :is="iconOf(n.type)" /></el-icon>
        </div>
        <div class="body">
          <div class="title-row">
            <strong>{{ n.title }}</strong>
            <time>{{ formatTime(n.createdAt) }}</time>
          </div>
          <p>{{ n.content }}</p>
        </div>
        <i v-if="n.isRead === 0" class="unread-dot"></i>
      </div>
      <el-empty v-if="!loading && !list.length" :description="t('notifications.empty')" />
    </div>

    <div class="pager" v-if="total > size">
      <el-pagination background layout="prev, pager, next" :total="total" :page-size="size"
        :current-page="page" @current-change="changePage" />
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import api from '@/api'

const router = useRouter()
const { t } = useI18n()
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = 10
const loading = ref(false)
const unread = ref(0)

function iconOf(type) {
  return { order: 'Tickets', audit: 'DocumentChecked', review: 'StarFilled', chat: 'ChatDotRound', system: 'Bell' }[type] || 'Bell'
}

function formatTime(v) {
  return v ? String(v).replace('T', ' ').slice(0, 16) : ''
}

async function load() {
  loading.value = true
  try {
    const data = await api.notifications({ page: page.value, size })
    list.value = data.records
    total.value = data.total
    unread.value = data.records.filter((n) => n.isRead === 0).length
  } finally {
    loading.value = false
  }
}

async function open(n) {
  if (n.isRead === 0) {
    await api.readNotification(n.id)
    n.isRead = 1
  }
  const routes = { order: '/orders', audit: '/my-books', review: '/profile', chat: '/chat' }
  if (routes[n.type]) router.push(routes[n.type])
}

async function readAll() {
  await api.readAllNotifications()
  list.value.forEach((n) => { n.isRead = 1 })
  unread.value = 0
}

function changePage(p) {
  page.value = p
  load()
}

onMounted(load)
</script>

<style scoped>
.head-row {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
}

.notice-list {
  padding: 6px 24px;
}

.notice-item {
  display: flex;
  gap: 14px;
  padding: 18px 0;
  border-bottom: 1px dashed var(--line);
  cursor: pointer;
  position: relative;
}

.notice-item:last-child {
  border-bottom: none;
}

.notice-item.unread .title-row strong {
  color: var(--brand);
}

.icon {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  display: grid;
  place-items: center;
  background: var(--brand-soft);
  color: var(--brand);
  flex-shrink: 0;
}

.icon.order { background: #eef3fb; color: #3f6aa8; }
.icon.audit { background: #fdf4e3; color: #a5761c; }
.icon.review { background: #fbeceb; color: #b04a47; }

.body {
  flex: 1;
  min-width: 0;
}

.title-row {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: baseline;
}

.title-row strong {
  font-size: 14px;
}

.title-row time {
  font-size: 11px;
  color: #9aa7ae;
  flex-shrink: 0;
}

.body p {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--muted);
  line-height: 1.7;
}

.unread-dot {
  position: absolute;
  right: 0;
  top: 24px;
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #c0504d;
}

.pager {
  display: flex;
  justify-content: center;
  margin-top: 24px;
}
</style>
