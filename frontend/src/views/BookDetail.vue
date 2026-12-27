<template>
  <div class="page detail-page" v-loading="loading">
    <el-breadcrumb separator="/" class="crumb">
      <el-breadcrumb-item :to="{ path: '/' }">{{ t('nav.home') }}</el-breadcrumb-item>
      <el-breadcrumb-item :to="{ path: '/books' }">{{ t('nav.books') }}</el-breadcrumb-item>
      <el-breadcrumb-item>{{ book?.title || t('bookDetail.title') }}</el-breadcrumb-item>
    </el-breadcrumb>

    <template v-if="book">
      <div v-if="book.owner && book.status !== 'approved'" :class="['owner-banner', book.status]">
        <el-icon><InfoFilled /></el-icon>
        <span v-if="book.status === 'pending'">{{ t('bookDetail.pendingNotice') }}</span>
        <span v-else-if="book.status === 'rejected'">{{ t('bookDetail.rejectedNotice', { reason: book.rejectReason }) }}</span>
        <span v-else-if="book.status === 'off_shelf'">{{ t('bookDetail.offShelfNotice') }}</span>
        <span v-else>{{ t('bookDetail.soldNotice') }}</span>
      </div>

      <div class="main card">
        <div class="gallery">
          <div class="main-image">
            <img v-if="currentImage" :src="currentImage" :alt="book.title" />
            <div v-else class="image-fallback"><span>{{ book.title }}</span></div>
            <span class="badge">{{ t('common.conditionNew', { level: book.conditionLevel }) }}</span>
          </div>
          <div class="thumbs">
            <div v-for="(img, i) in images" :key="img" :class="['thumb', { active: i === activeImage }]" @click="activeImage = i">
              <img :src="img" :alt="t('bookDetail.imageAlt', { n: i + 1 })" />
            </div>
          </div>
        </div>

        <div class="info">
          <div class="title-row">
            <h1 class="serif">{{ book.title }}</h1>
            <el-tag v-if="book.status === 'sold'" type="info" effect="dark">{{ t('common.sold') }}</el-tag>
            <el-tag v-else-if="book.status === 'pending'" type="warning">{{ t('bookDetail.pendingTag') }}</el-tag>
            <el-tag v-else-if="book.status === 'rejected'" type="danger">{{ t('bookDetail.rejectedTag') }}</el-tag>
          </div>
          <p class="subtitle">{{ t('bookDetail.byline', { author: book.author || t('common.unknownAuthor'), publisher: book.publisher || t('bookDetail.publisherMissing') }) }}</p>

          <div class="price-box">
            <span class="now"><small>¥</small>{{ Number(book.price).toFixed(2) }}</span>
            <span v-if="book.originalPrice" class="origin">{{ t('bookDetail.originalPrice', { price: Number(book.originalPrice).toFixed(2) }) }}</span>
            <span class="save" v-if="book.originalPrice">
              {{ t('bookDetail.saving', { amount: Math.max(0, (book.originalPrice - book.price)).toFixed(2) }) }}
            </span>
          </div>

          <div class="meta-grid">
            <div><span>{{ t('bookDetail.category') }}</span><strong>{{ book.categoryName || t('bookDetail.uncategorized') }}</strong></div>
            <div><span>{{ t('bookDetail.major') }}</span><strong>{{ book.major || t('bookDetail.anyMajor') }}</strong></div>
            <div><span>{{ t('bookDetail.course') }}</span><strong>{{ book.course || t('bookDetail.notFilled') }}</strong></div>
            <div><span>ISBN</span><strong>{{ book.isbn || t('bookDetail.notFilled') }}</strong></div>
            <div><span>{{ t('bookDetail.views') }}</span><strong>{{ book.viewCount }}</strong></div>
            <div><span>{{ t('bookDetail.listedAt') }}</span><strong>{{ formatDate(book.createdAt) }}</strong></div>
          </div>

          <div class="desc">
            <h3>{{ t('bookDetail.descTitle') }}</h3>
            <p>{{ book.description || t('bookDetail.descEmpty') }}</p>
          </div>

          <div class="actions" v-if="!book.owner">
            <el-button type="primary" size="large" :disabled="book.status !== 'approved'" @click="buyNow">
              <el-icon><Lightning /></el-icon> {{ t('bookDetail.buyNow') }}
            </el-button>
            <el-button size="large" :disabled="book.status !== 'approved'" @click="addCart">
              <el-icon><ShoppingCart /></el-icon> {{ t('bookDetail.addCart') }}
            </el-button>
            <el-button size="large" :type="book.favorited ? 'warning' : 'default'" plain @click="toggleFavorite">
              <el-icon><StarFilled v-if="book.favorited" /><Star v-else /></el-icon>
              {{ book.favorited ? t('bookDetail.favorited') : t('bookDetail.favorite') }}
            </el-button>
            <el-button size="large" text @click="contactSeller">
              <el-icon><ChatDotRound /></el-icon> {{ t('bookDetail.contactSeller') }}
            </el-button>
            <el-button size="large" text type="danger" @click="openReport('book', book.id)">
              <el-icon><Warning /></el-icon> {{ t('bookDetail.reportBook') }}
            </el-button>
          </div>
          <div class="actions" v-else>
            <el-button type="primary" size="large" @click="editBook"><el-icon><Edit /></el-icon> {{ t('bookDetail.editBook') }}</el-button>
            <el-button size="large" v-if="book.status === 'approved'" @click="offShelf">{{ t('bookDetail.offShelf') }}</el-button>
            <el-button size="large" text @click="$router.push('/my-books')">{{ t('bookDetail.backToMyBooks') }}</el-button>
          </div>
        </div>
      </div>

      <div class="lower">
        <div class="reviews card">
          <div class="panel-head">
            <h3>{{ t('bookDetail.reviewsTitle') }}</h3>
            <div class="review-stats" v-if="stats.total">
              <strong>{{ Number(stats.avgRating).toFixed(1) }}</strong>
              <el-rate :model-value="Number(stats.avgRating)" disabled show-score score-template="" />
              <span>{{ t('bookDetail.reviewSummary', { total: stats.total, rate: stats.goodRate }) }}</span>
            </div>
          </div>
          <div v-if="reviews.length" class="review-list">
            <div v-for="r in reviews" :key="r.id" class="review-item">
              <div class="avatar">{{ (r.fromUserName || t('common.classmate'))[0] }}</div>
              <div class="review-body">
                <div class="review-top">
                  <strong>{{ r.fromUserName || t('bookDetail.anonymous') }}</strong>
                  <el-rate :model-value="r.rating" disabled size="small" />
                  <time>{{ formatDate(r.createdAt) }}</time>
                </div>
                <p>{{ r.content || t('bookDetail.reviewEmpty') }}</p>
                <div class="review-ops">
                  <el-button text size="small" type="danger" @click="openReport('review', r.id)">{{ t('bookDetail.report') }}</el-button>
                </div>
              </div>
            </div>
          </div>
          <el-empty v-else :description="t('bookDetail.noReviews')" :image-size="80" />
        </div>

        <aside class="seller card">
          <div class="seller-head">
            <div class="seller-avatar">
              <img v-if="book.sellerAvatar" :src="book.sellerAvatar" alt="" />
              <span v-else>{{ (book.sellerNickname || t('common.classmate'))[0] }}</span>
            </div>
            <div>
              <h4>{{ book.sellerNickname || t('common.classmate') }}</h4>
              <p>{{ book.sellerPhoneMasked || t('bookDetail.phoneProtected') }}</p>
            </div>
          </div>
          <div class="credit">
            <div class="credit-row">
              <span>{{ t('bookDetail.creditScore') }}</span>
              <strong>{{ book.sellerCreditScore ?? 60 }}</strong>
            </div>
            <el-progress :percentage="book.sellerCreditScore ?? 60" :stroke-width="10" :show-text="false"
              :color="creditColor" />
            <p class="credit-tip">{{ t('bookDetail.creditTip') }}</p>
          </div>
          <div class="seller-stats">
            <div><strong>{{ book.sellerBookCount ?? 0 }}</strong><span>{{ t('home.booksOnSale') }}</span></div>
            <div><strong>{{ book.sellerReviewCount ?? 0 }}</strong><span>{{ t('bookDetail.reviewsReceived') }}</span></div>
          </div>
          <el-button class="contact" @click="contactSeller"><el-icon><ChatDotRound /></el-icon> {{ t('bookDetail.contactSeller') }}</el-button>
          <div class="safe-tip">
            <el-icon><Warning /></el-icon>
            <p>{{ t('bookDetail.safeTip') }}</p>
          </div>
        </aside>
      </div>
    </template>

    <el-empty v-else-if="!loading" :description="t('bookDetail.notFound')" />

    <el-dialog v-model="reportVisible" :title="reportTitle" width="440px">
      <el-form label-width="90px">
        <el-form-item :label="t('bookDetail.reportTarget')">{{ reportTarget }}</el-form-item>
        <el-form-item :label="t('bookDetail.reportReason')">
          <el-select v-model="reportForm.reasonCode" style="width: 100%">
            <el-option v-for="r in reportReasons" :key="r.value" :label="r.label" :value="r.value" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('bookDetail.reportDesc')">
          <el-input v-model="reportForm.description" type="textarea" :rows="3" maxlength="500" show-word-limit
            :placeholder="t('bookDetail.reportPlaceholder')" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="reportVisible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="reportSubmitting" @click="submitReport">{{ t('bookDetail.submitReport') }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '@/api'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const { t } = useI18n()
const store = useUserStore()
const book = ref(null)
const reviews = ref([])
const stats = ref({ total: 0, avgRating: 0, goodRate: 0 })
const loading = ref(true)
const activeImage = ref(0)

const images = computed(() => {
  if (!book.value) return []
  const list = book.value.images?.length ? book.value.images : (book.value.coverImage ? [book.value.coverImage] : [])
  return list
})
const currentImage = computed(() => images.value[activeImage.value] || '')
const creditColor = computed(() => {
  const score = book.value?.sellerCreditScore ?? 60
  if (score >= 85) return '#4f8a5b'
  if (score >= 70) return '#d99a2b'
  return '#c0504d'
})

function formatDate(v) {
  return v ? String(v).replace('T', ' ').slice(0, 16) : ''
}

async function load() {
  loading.value = true
  try {
    book.value = await api.bookDetail(route.params.id)
    if (book.value?.sellerId) {
      const [r, s] = await Promise.all([
        api.bookReviews(book.value.id),
        api.reviewStats(book.value.sellerId)
      ])
      reviews.value = r
      stats.value = s
    }
  } catch (e) {
    book.value = null
  } finally {
    loading.value = false
  }
}

function requireLogin() {
  if (!store.isLogin) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return false
  }
  return true
}

async function addCart() {
  if (!requireLogin()) return
  try {
    await api.addCart(book.value.id)
    ElMessage.success(t('bookDetail.addedCart'))
  } catch (e) {}
}

async function buyNow() {
  if (!requireLogin()) return
  try {
    await api.createOrders({ bookIds: [book.value.id] })
    ElMessage.success(t('bookDetail.orderCreated'))
    router.push({ path: '/orders', query: { view: 'buyer', status: 'pending' } })
  } catch (e) {}
}

async function toggleFavorite() {
  if (!requireLogin()) return
  const favored = await api.toggleFavorite(book.value.id)
  book.value.favorited = favored
  ElMessage.success(favored ? t('bookDetail.favoritedToast') : t('bookDetail.unfavorited'))
}

function contactSeller() {
  if (!requireLogin()) return
  router.push({ path: '/chat', query: { peer: book.value.sellerId } })
}

function editBook() {
  router.push(`/book/${book.value.id}/edit`)
}

async function offShelf() {
  try {
    await ElMessageBox.confirm(t('bookDetail.offShelfConfirm'), t('bookDetail.offShelfTitle'), { type: 'warning' })
    await api.offShelf(book.value.id)
    ElMessage.success(t('bookDetail.offShelfDone'))
    load()
  } catch (e) {}
}

const reportVisible = ref(false)
const reportSubmitting = ref(false)
const reportMode = ref('book')
const reportTargetId = ref(null)
const reportForm = reactive({ targetType: 'book', targetId: null, reasonCode: 'spam', description: '' })

const reportTitle = computed(() => (reportMode.value === 'book' ? t('bookDetail.reportBookTitle') : t('bookDetail.reportReviewTitle')))
const reportTarget = computed(() => (reportMode.value === 'book'
  ? t('bookDetail.reportTargetBook', { title: book.value?.title || '' })
  : t('bookDetail.reportTargetReview', { id: reportTargetId.value })))

const reportReasons = computed(() => [
  { label: t('bookDetail.reason.spam'), value: 'spam' },
  { label: t('bookDetail.reason.fraud'), value: 'fraud' },
  { label: t('bookDetail.reason.abuse'), value: 'abuse' },
  { label: t('bookDetail.reason.porn'), value: 'porn' },
  { label: t('bookDetail.reason.illegal'), value: 'illegal' },
  { label: t('bookDetail.reason.other'), value: 'other' }
])

function openReport(type, id) {
  if (!requireLogin()) return
  Object.assign(reportForm, { targetType: type, targetId: id, reasonCode: 'spam', description: '' })
  reportMode.value = type
  reportTargetId.value = id
  reportVisible.value = true
}

async function submitReport() {
  reportSubmitting.value = true
  try {
    await api.reportContent({ ...reportForm })
    ElMessage.success(t('bookDetail.reportSubmitted'))
    reportVisible.value = false
  } finally {
    reportSubmitting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.crumb {
  margin-bottom: 18px;
}

.owner-banner {
  display: flex;
  gap: 8px;
  align-items: center;
  padding: 12px 16px;
  border-radius: 12px;
  font-size: 13px;
  margin-bottom: 16px;
  background: var(--accent-soft);
  color: #8a5a12;
}

.owner-banner.rejected {
  background: #fbeceb;
  color: #a3403d;
}

.main {
  display: flex;
  gap: 38px;
  padding: 28px;
}

.gallery {
  width: 380px;
  flex-shrink: 0;
}

.main-image {
  position: relative;
  aspect-ratio: 3 / 4;
  border-radius: 14px;
  overflow: hidden;
  background: #eee9de;
}

.main-image img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.image-fallback {
  height: 100%;
  display: grid;
  place-items: center;
  background: linear-gradient(160deg, #2f6b5e, #6b9a8c);
  color: #fff;
  font-size: 22px;
  padding: 24px;
  text-align: center;
  font-family: 'Noto Serif SC', serif;
}

.badge {
  position: absolute;
  left: 12px;
  top: 12px;
  background: rgba(255, 255, 255, 0.92);
  color: var(--brand-dark);
  font-size: 12px;
  font-weight: 700;
  padding: 4px 10px;
  border-radius: 999px;
}

.thumbs {
  display: flex;
  gap: 10px;
  margin-top: 12px;
}

.thumb {
  width: 70px;
  height: 90px;
  border-radius: 8px;
  overflow: hidden;
  border: 2px solid transparent;
  cursor: pointer;
  background: #eee9de;
}

.thumb.active {
  border-color: var(--brand);
}

.thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.title-row {
  display: flex;
  gap: 12px;
  align-items: flex-start;
}

.title-row h1 {
  font-size: 30px;
  line-height: 1.4;
  flex: 1;
}

.subtitle {
  color: var(--muted);
  font-size: 14px;
  margin: 10px 0 16px;
}

.price-box {
  background: linear-gradient(120deg, #fdf4e3, #f9efe0);
  border: 1px solid #f0e2c4;
  border-radius: 12px;
  padding: 16px 20px;
  display: flex;
  align-items: baseline;
  gap: 14px;
}

.price-box .now {
  color: var(--danger);
  font-size: 38px;
  font-weight: 800;
}

.price-box .now small {
  font-size: 18px;
}

.price-box .origin {
  color: #9aa3a8;
  text-decoration: line-through;
  font-size: 13px;
}

.price-box .save {
  background: #fbe4d8;
  color: #b25c34;
  font-size: 12px;
  padding: 2px 8px;
  border-radius: 999px;
}

.meta-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px 20px;
  margin: 22px 0;
}

.meta-grid div {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.meta-grid span {
  font-size: 12px;
  color: var(--muted);
}

.meta-grid strong {
  font-size: 13px;
  font-weight: 600;
}

.desc {
  border-top: 1px dashed var(--line);
  padding-top: 16px;
  margin-top: auto;
}

.desc h3 {
  font-size: 15px;
  margin-bottom: 8px;
}

.desc p {
  color: #4a5a63;
  font-size: 13px;
  line-height: 1.9;
  white-space: pre-wrap;
  margin: 0;
}

.actions {
  display: flex;
  gap: 10px;
  margin-top: 22px;
  flex-wrap: wrap;
}

.lower {
  display: flex;
  gap: 22px;
  margin-top: 22px;
  align-items: flex-start;
}

.reviews {
  flex: 1;
  padding: 24px;
  min-width: 0;
}

.panel-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 16px;
}

.panel-head h3 {
  font-size: 17px;
}

.review-stats {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  color: var(--muted);
}

.review-stats strong {
  font-size: 22px;
  color: var(--accent);
}

.review-list {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.review-item {
  display: flex;
  gap: 12px;
}

.avatar {
  width: 38px;
  height: 38px;
  border-radius: 50%;
  background: var(--brand-soft);
  color: var(--brand);
  display: grid;
  place-items: center;
  font-weight: 700;
  flex-shrink: 0;
}

.review-body {
  flex: 1;
  min-width: 0;
}

.review-top {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.review-top strong {
  font-size: 13px;
}

.review-top time {
  font-size: 12px;
  color: #9aa7ae;
}

.review-body p {
  margin: 6px 0 0;
  font-size: 13px;
  color: #4a5a63;
  line-height: 1.8;
}

.review-ops {
  display: flex;
  justify-content: flex-end;
}

.seller {
  width: 300px;
  flex-shrink: 0;
  padding: 22px;
}

.seller-head {
  display: flex;
  gap: 12px;
  align-items: center;
}

.seller-avatar {
  width: 52px;
  height: 52px;
  border-radius: 50%;
  overflow: hidden;
  background: linear-gradient(135deg, var(--brand), var(--brand-light));
  color: #fff;
  display: grid;
  place-items: center;
  font-size: 20px;
  font-weight: 700;
}

.seller-avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.seller-head h4 {
  font-size: 15px;
  margin-bottom: 4px;
}

.seller-head p {
  margin: 0;
  font-size: 12px;
  color: var(--muted);
}

.credit {
  margin-top: 18px;
  background: #faf8f2;
  border-radius: 12px;
  padding: 14px;
}

.credit-row {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  margin-bottom: 8px;
  font-size: 13px;
  color: var(--muted);
}

.credit-row strong {
  font-size: 22px;
  color: var(--brand);
}

.credit-tip {
  margin: 8px 0 0;
  font-size: 11px;
  color: #9aa7ae;
  line-height: 1.6;
}

.seller-stats {
  display: flex;
  margin: 18px 0;
}

.seller-stats div {
  flex: 1;
  text-align: center;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.seller-stats div + div {
  border-left: 1px solid var(--line);
}

.seller-stats strong {
  font-size: 18px;
}

.seller-stats span {
  font-size: 12px;
  color: var(--muted);
}

.contact {
  width: 100%;
}

.safe-tip {
  margin-top: 16px;
  display: flex;
  gap: 8px;
  font-size: 11px;
  color: #8a5a12;
  background: var(--accent-soft);
  border-radius: 10px;
  padding: 10px;
  line-height: 1.6;
}

.safe-tip p {
  margin: 0;
}

@media (max-width: 900px) {
  .main {
    flex-direction: column;
  }
  .gallery {
    width: 100%;
  }
  .lower {
    flex-direction: column;
  }
  .seller {
    width: 100%;
  }
  .meta-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}
</style>
