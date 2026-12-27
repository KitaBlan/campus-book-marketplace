<template>
  <div class="page mybooks-page">
    <div class="head-row">
      <div>
        <h1 class="page-title serif">{{ t('myBooks.title') }}</h1>
        <p class="page-sub">{{ t('myBooks.sub') }}</p>
      </div>
      <el-button type="primary" @click="$router.push('/publish')"><el-icon><Plus /></el-icon> {{ t('myBooks.publishNew') }}</el-button>
    </div>

    <div class="status-chips">
      <button v-for="s in statuses" :key="s.value" :class="{ active: status === s.value }" @click="changeStatus(s.value)">
        {{ s.label }}
      </button>
    </div>

    <div v-loading="loading" class="book-list">
      <div v-for="book in books" :key="book.id" class="row card">
        <div class="cover" @click="open(book)">
          <img v-if="book.coverImage" :src="book.coverImage" :alt="book.title" />
          <div v-else class="fallback">{{ book.title }}</div>
        </div>
        <div class="info">
          <h3 @click="open(book)">{{ book.title }}</h3>
          <p class="muted">{{ book.author }} · {{ book.categoryName }} · {{ t('common.conditionNew', { level: book.conditionLevel }) }}</p>
          <p class="muted">{{ t('myBooks.views', { count: book.viewCount }) }} · {{ t('myBooks.publishedAt', { date: formatDate(book.createdAt) }) }}</p>
          <p v-if="book.status === 'rejected'" class="reject">{{ t('myBooks.rejectReason') }}{{ book.rejectReason }}</p>
        </div>
        <div class="price-col">
          <span class="price"><small>¥</small>{{ Number(book.price).toFixed(2) }}</span>
          <el-tag :type="statusType(book.status)" size="small">{{ statusLabel(book.status) }}</el-tag>
        </div>
        <div class="actions">
          <el-button size="small" text type="primary" @click="open(book)">{{ t('myBooks.view') }}</el-button>
          <el-button v-if="book.status !== 'sold'" size="small" text @click="edit(book)">{{ t('common.edit') }}</el-button>
          <el-button v-if="book.status === 'approved'" size="small" text @click="offShelf(book)">{{ t('bookDetail.offShelf') }}</el-button>
          <el-button v-if="book.status !== 'sold'" size="small" text type="danger" @click="remove(book)">{{ t('common.delete') }}</el-button>
        </div>
      </div>
      <el-empty v-if="!loading && !books.length" :description="t('myBooks.empty')">
        <el-button type="primary" plain @click="$router.push('/publish')">{{ t('myBooks.publishFirst') }}</el-button>
      </el-empty>
    </div>

    <div class="pager" v-if="total > size">
      <el-pagination background layout="prev, pager, next" :total="total" :page-size="size"
        :current-page="page" @current-change="changePage" />
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '@/api'

const router = useRouter()
const { t } = useI18n()
const books = ref([])
const total = ref(0)
const page = ref(1)
const size = 8
const status = ref('')
const loading = ref(false)

const statuses = computed(() => [
  { label: t('common.all'), value: '' },
  { label: t('myBooks.status.pending'), value: 'pending' },
  { label: t('myBooks.status.approved'), value: 'approved' },
  { label: t('myBooks.status.rejected'), value: 'rejected' },
  { label: t('myBooks.status.offShelf'), value: 'off_shelf' },
  { label: t('myBooks.status.sold'), value: 'sold' }
])

function statusLabel(s) {
  const map = {
    pending: t('myBooks.status.pending'),
    approved: t('myBooks.status.approved'),
    rejected: t('myBooks.status.rejected'),
    off_shelf: t('myBooks.status.offShelf'),
    sold: t('myBooks.status.sold')
  }
  return map[s] || s
}

function statusType(s) {
  return { pending: 'warning', approved: 'success', rejected: 'danger', off_shelf: 'info', sold: 'info' }[s] || 'info'
}

function formatDate(v) {
  return v ? String(v).slice(0, 10) : ''
}

async function load() {
  loading.value = true
  try {
    const data = await api.myBooks({ status: status.value || undefined, page: page.value, size })
    books.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

function changeStatus(value) {
  status.value = value
  page.value = 1
  load()
}

function changePage(p) {
  page.value = p
  load()
}

function open(book) {
  router.push(`/book/${book.id}`)
}

function edit(book) {
  router.push(`/book/${book.id}/edit`)
}

async function offShelf(book) {
  await ElMessageBox.confirm(t('myBooks.offShelfConfirm', { title: book.title }), t('bookDetail.offShelfTitle'), { type: 'warning' })
  await api.offShelf(book.id)
  ElMessage.success(t('bookDetail.offShelfDone'))
  load()
}

async function remove(book) {
  await ElMessageBox.confirm(t('myBooks.deleteConfirm', { title: book.title }), t('myBooks.deleteTitle'), { type: 'warning' })
  await api.deleteBook(book.id)
  ElMessage.success(t('myBooks.deleted'))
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

.status-chips {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 18px;
}

.status-chips button {
  border: 1px solid var(--line);
  background: #fff;
  border-radius: 999px;
  padding: 7px 16px;
  font-size: 13px;
  color: var(--muted);
  cursor: pointer;
}

.status-chips button.active {
  background: var(--brand);
  border-color: var(--brand);
  color: #fff;
  font-weight: 600;
}

.book-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-height: 160px;
}

.row {
  display: flex;
  gap: 18px;
  padding: 16px 20px;
  align-items: center;
}

.cover {
  width: 76px;
  height: 100px;
  border-radius: 8px;
  overflow: hidden;
  background: #eee9de;
  flex-shrink: 0;
  cursor: pointer;
}

.cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.fallback {
  height: 100%;
  display: grid;
  place-items: center;
  background: linear-gradient(160deg, #2f6b5e, #6b9a8c);
  color: #fff;
  font-size: 11px;
  padding: 6px;
  text-align: center;
}

.info {
  flex: 1;
  min-width: 0;
}

.info h3 {
  font-size: 16px;
  margin-bottom: 6px;
  cursor: pointer;
}

.info h3:hover {
  color: var(--brand);
}

.info p {
  font-size: 12px;
  margin: 0 0 4px;
}

.reject {
  color: var(--danger);
}

.price-col {
  display: flex;
  flex-direction: column;
  gap: 6px;
  align-items: flex-end;
  flex-shrink: 0;
}

.actions {
  display: flex;
  flex-direction: column;
  gap: 2px;
  flex-shrink: 0;
}

.pager {
  display: flex;
  justify-content: center;
  margin-top: 24px;
}
</style>
