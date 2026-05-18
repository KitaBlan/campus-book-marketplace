<template>
  <div class="book-detail page-container" v-loading="loading">
    <div v-if="!loading && book" class="detail-content">
      <el-breadcrumb class="breadcrumb" separator="/">
        <el-breadcrumb-item :to="{ path: '/' }">首页</el-breadcrumb-item>
        <el-breadcrumb-item>{{ book.title }}</el-breadcrumb-item>
      </el-breadcrumb>

      <div class="detail-main">
        <!-- Image Gallery -->
        <div class="image-gallery">
          <div class="main-image">
            <el-image :src="currentImage || book.coverImage || ''" fit="contain" class="main-img">
              <template #error>
                <div class="img-placeholder">
                  <svg viewBox="0 0 64 64" fill="none" width="64" height="64">
                    <rect x="10" y="6" width="44" height="52" rx="4" fill="#e2e8f0"/>
                    <path d="M22 18h20M22 24h14M22 30h18M22 36h10" stroke="#cbd5e1" stroke-width="2" stroke-linecap="round"/>
                  </svg>
                  <span>暂无图片</span>
                </div>
              </template>
            </el-image>
          </div>
          <div class="thumbnail-strip" v-if="images.length > 1">
            <button v-for="(img, index) in images" :key="index" class="thumbnail" :class="{ active: currentImage === img }" @click="currentImage = img">
              <el-image :src="img" fit="cover" />
            </button>
          </div>
        </div>

        <!-- Book Info -->
        <div class="book-info-section">
          <div class="status-row" v-if="book.status !== 'approved'">
            <el-tag :type="statusTagType" size="large" effect="dark" round>
              {{ statusLabel }}
            </el-tag>
          </div>

          <h1 class="book-title">{{ book.title }}</h1>

          <div class="book-meta-info">
            <div class="meta-item" v-if="book.author">
              <span class="meta-icon">
                <svg viewBox="0 0 16 16" fill="none" width="16" height="16"><circle cx="8" cy="5" r="3" stroke="#94a3b8" stroke-width="1.2"/><path d="M3 14c0-2.8 2.2-5 5-5s5 2.2 5 5" stroke="#94a3b8" stroke-width="1.2" stroke-linecap="round"/></svg>
              </span>
              <span>{{ book.author }}</span>
            </div>
            <div class="meta-item" v-if="book.isbn">
              <span class="meta-icon">
                <svg viewBox="0 0 16 16" fill="none" width="16" height="16"><rect x="2" y="3" width="12" height="10" rx="1" stroke="#94a3b8" stroke-width="1.2"/><path d="M5 7h6M5 10h4" stroke="#94a3b8" stroke-width="1.2" stroke-linecap="round"/></svg>
              </span>
              <span>{{ book.isbn }}</span>
            </div>
            <div class="meta-item" v-if="book.categoryName">
              <span class="meta-icon">
                <svg viewBox="0 0 16 16" fill="none" width="16" height="16"><rect x="2" y="2" width="5" height="5" rx="1" stroke="#94a3b8" stroke-width="1.2"/><rect x="9" y="2" width="5" height="5" rx="1" stroke="#94a3b8" stroke-width="1.2"/><rect x="2" y="9" width="5" height="5" rx="1" stroke="#94a3b8" stroke-width="1.2"/><rect x="9" y="9" width="5" height="5" rx="1" stroke="#94a3b8" stroke-width="1.2"/></svg>
              </span>
              <span>{{ book.categoryName }}</span>
            </div>
            <div class="meta-item">
              <el-tag :type="conditionTagType" size="small" effect="plain" round>{{ conditionLabel }}</el-tag>
            </div>
          </div>

          <div class="price-section">
            <div class="price-main">
              <span class="price-symbol">&yen;</span>
              <span class="price-value">{{ book.price }}</span>
            </div>
            <div class="price-original" v-if="book.originalPrice && book.originalPrice > book.price">
              <span class="orig-label">原价</span>
              <span class="orig-value">&yen;{{ book.originalPrice }}</span>
              <span class="discount-tag">省{{ ((1 - book.price / book.originalPrice) * 100).toFixed(0) }}%</span>
            </div>
          </div>

          <div class="description-section" v-if="book.description">
            <h3 class="section-title">书籍描述</h3>
            <p class="description-text">{{ book.description }}</p>
          </div>

          <!-- Seller Card -->
          <div class="seller-card" v-if="sellerInfo">
            <div class="seller-main">
              <el-avatar :size="48" :src="sellerInfo.avatar || ''" class="seller-avatar">
                {{ sellerInfo.nickname?.charAt(0) || sellerInfo.username?.charAt(0) || '?' }}
              </el-avatar>
              <div class="seller-info">
                <span class="seller-name">{{ sellerInfo.nickname || sellerInfo.username }}</span>
                <div class="seller-credit" v-if="sellerCredit > 0">
                  <el-rate v-model="sellerCreditDisplay" disabled show-score score-template="{value}分" :max="5" size="small" />
                </div>
                <span v-else class="no-credit">暂无信用评分</span>
              </div>
            </div>
            <el-button v-if="!isOwner" type="primary" plain size="default" round @click="contactSeller" :icon="ChatDotSquare">
              联系卖家
            </el-button>
          </div>

          <!-- Actions -->
          <div class="action-buttons" v-if="!isOwner && book.status === 'approved'">
            <el-button type="primary" size="large" class="btn-buy" @click="buyNow" :icon="ShoppingCart">
              立即购买
            </el-button>
            <el-button size="large" class="btn-cart" @click="addToCartHandler" :icon="Plus">
              加入购物车
            </el-button>
            <el-button size="large" class="btn-fav" @click="toggleFavorite">
              <el-icon><StarFilled v-if="isFavorited" /><Star v-else /></el-icon>
              {{ isFavorited ? '已收藏' : '收藏' }}
            </el-button>
          </div>
          <div class="action-buttons" v-else-if="isOwner">
            <el-tag type="info" size="large" effect="plain" round>这是您发布的书籍</el-tag>
          </div>
        </div>
      </div>

      <!-- Reviews -->
      <div class="reviews-section" v-if="reviews.length > 0">
        <div class="section-header">
          <span class="section-title">用户评价</span>
        </div>
        <div class="review-list">
          <div v-for="review in reviews" :key="review.id" class="review-item">
            <div class="review-header">
              <el-avatar :size="36" :src="review.reviewerAvatar || ''">{{ review.reviewerName?.charAt(0) || '?' }}</el-avatar>
              <div class="review-meta">
                <span class="review-user">{{ review.reviewerName || '用户' }}</span>
                <el-rate v-model="review.rating" disabled :max="5" size="small" />
              </div>
              <span class="review-time">{{ formatDate(review.createTime) }}</span>
            </div>
            <p class="review-content">{{ review.content }}</p>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ChatDotSquare, ShoppingCart, Plus, StarFilled, Star } from '@element-plus/icons-vue'
import { getBookById } from '@/api/book'
import { addFavorite, removeFavorite, checkFavorite } from '@/api/favorite'
import { addToCart } from '@/api/cart'
import { createOrder } from '@/api/order'
import { getUserReviews } from '@/api/review'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const book = ref(null)
const loading = ref(true)
const currentImage = ref('')
const isFavorited = ref(false)
const sellerInfo = ref(null)
const sellerCredit = ref(0)
const reviews = ref([])

const isOwner = computed(() => userStore.isLoggedIn && book.value && userStore.userInfo?.id === book.value.userId)

const images = computed(() => {
  const imgs = []
  if (book.value?.coverImage) imgs.push(book.value.coverImage)
  if (book.value?.imageUrls && Array.isArray(book.value.imageUrls)) imgs.push(...book.value.imageUrls)
  return imgs
})

const sellerCreditDisplay = computed({ get: () => Math.round(sellerCredit.value / 20), set: () => {} })

const conditionLabel = computed(() => {
  const map = { 1: '全新', 2: '几乎全新', 3: '良好', 4: '一般', 5: '较差' }
  return map[book.value?.conditionLevel] || '良好'
})

const conditionTagType = computed(() => {
  const map = { 1: 'success', 2: 'primary', 3: 'warning', 4: 'danger', 5: 'info' }
  return map[book.value?.conditionLevel] || 'warning'
})

const statusLabel = computed(() => {
  const map = { sold: '已售出', off_shelf: '已下架', pending: '审核中', rejected: '已驳回' }
  return map[book.value?.status] || book.value?.status
})

const statusTagType = computed(() => {
  const map = { sold: 'danger', off_shelf: 'warning', pending: 'info', rejected: 'danger' }
  return map[book.value?.status] || 'info'
})

onMounted(async () => {
  await fetchBook()
  if (userStore.isLoggedIn) await checkFavoriteStatus()
  await fetchReviews()
})

async function fetchBook() {
  loading.value = true
  try {
    const id = route.params.id
    const res = await getBookById(id)
    book.value = res.data
    if (images.value.length > 0) currentImage.value = images.value[0]
    sellerInfo.value = { nickname: res.data.sellerName, avatar: res.data.sellerAvatar, id: res.data.userId }
    sellerCredit.value = res.data.sellerCreditScore || 60
  } catch { ElMessage.error('获取书籍详情失败') }
  finally { loading.value = false }
}

async function checkFavoriteStatus() {
  try { const res = await checkFavorite(route.params.id); isFavorited.value = res.data === true } catch { isFavorited.value = false }
}

async function fetchReviews() {
  try { const res = await getUserReviews(book.value?.userId); reviews.value = res.data || [] } catch { reviews.value = [] }
}

async function toggleFavorite() {
  if (!userStore.isLoggedIn) { ElMessage.warning('请先登录'); router.push('/login'); return }
  try {
    if (isFavorited.value) { await removeFavorite(book.value.id); isFavorited.value = false; ElMessage.success('已取消收藏') }
    else { await addFavorite(book.value.id); isFavorited.value = true; ElMessage.success('已收藏') }
  } catch { ElMessage.error('操作失败') }
}

async function addToCartHandler() {
  if (!userStore.isLoggedIn) { ElMessage.warning('请先登录'); router.push('/login'); return }
  try { await addToCart(book.value.id); ElMessage.success('已加入购物车') } catch { ElMessage.error('加入购物车失败') }
}

async function buyNow() {
  if (!userStore.isLoggedIn) { ElMessage.warning('请先登录'); router.push('/login'); return }
  try { await createOrder({ bookId: book.value.id }); ElMessage.success('下单成功'); router.push('/orders') } catch { ElMessage.error('下单失败，请重试') }
}

function contactSeller() {
  if (!userStore.isLoggedIn) { ElMessage.warning('请先登录'); router.push('/login'); return }
  const sellerId = book.value?.userId
  if (sellerId) router.push(`/chat/${sellerId}`)
}

function formatDate(dateStr) {
  if (!dateStr) return ''
  return new Date(dateStr).toLocaleDateString('zh-CN')
}
</script>

<style scoped lang="scss">
.book-detail { min-height: 400px; }

.breadcrumb { margin-bottom: 24px; }

.detail-main {
  display: flex;
  gap: 40px;
  margin-bottom: 40px;
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  padding: 32px;
  box-shadow: var(--shadow-md);
  border: 1px solid var(--border-color);
}

.image-gallery { width: 440px; flex-shrink: 0; }

.main-image {
  width: 100%;
  height: 440px;
  background: #f8fafc;
  border-radius: var(--radius-md);
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--border-color);

  .main-img { width: 100%; height: 100%; }

  .img-placeholder {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 10px;
    color: var(--text-secondary);
    font-size: 14px;
  }
}

.thumbnail-strip {
  display: flex;
  gap: 10px;
  margin-top: 12px;
}

.thumbnail {
  width: 68px;
  height: 68px;
  border-radius: var(--radius-sm);
  overflow: hidden;
  cursor: pointer;
  border: 2px solid transparent;
  padding: 0;
  background: none;
  transition: all 0.2s;
  flex-shrink: 0;

  &.active { border-color: var(--primary); box-shadow: 0 0 0 2px rgba(99, 102, 241, 0.2); }
  &:hover { border-color: var(--primary-light); }
}

.book-info-section { flex: 1; min-width: 0; }

.status-row { margin-bottom: 14px; }

.book-title {
  font-size: 26px;
  font-weight: 800;
  color: var(--text-primary);
  margin-bottom: 18px;
  line-height: 1.3;
}

.book-meta-info { margin-bottom: 24px; display: flex; flex-wrap: wrap; gap: 14px; }

.meta-item {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 14px;
  color: var(--text-regular);

  .meta-icon { display: flex; align-items: center; flex-shrink: 0; }
}

.price-section {
  display: flex;
  align-items: flex-end;
  gap: 16px;
  padding: 20px;
  background: linear-gradient(135deg, #fef2f2, #fff7ed, #fff);
  border-radius: var(--radius-md);
  margin-bottom: 24px;
  border: 1px solid rgba(239, 68, 68, 0.1);
}

.price-main {
  display: flex;
  align-items: baseline;

  .price-symbol { font-size: 22px; color: #ef4444; font-weight: 700; }
  .price-value { font-size: 36px; color: #ef4444; font-weight: 800; line-height: 1; }
}

.price-original {
  display: flex;
  align-items: center;
  gap: 8px;

  .orig-label { font-size: 12px; color: var(--text-secondary); }
  .orig-value { font-size: 15px; color: var(--text-placeholder); text-decoration: line-through; }
  .discount-tag {
    padding: 2px 8px;
    border-radius: 20px;
    font-size: 11px;
    font-weight: 700;
    color: #ef4444;
    background: rgba(239, 68, 68, 0.1);
  }
}

.description-section { margin-bottom: 24px; }

.section-title {
  font-size: 17px;
  font-weight: 700;
  color: var(--text-primary);
  margin-bottom: 12px;
}

.description-text {
  font-size: 14px;
  color: var(--text-regular);
  line-height: 1.8;
  white-space: pre-wrap;
}

.seller-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 18px;
  background: #f8fafc;
  border-radius: var(--radius-md);
  margin-bottom: 24px;
  border: 1px solid var(--border-color);
}

.seller-main { display: flex; align-items: center; gap: 14px; }

.seller-avatar { flex-shrink: 0; border: 2px solid #fff; box-shadow: var(--shadow-sm); }

.seller-info {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.seller-name { font-size: 16px; font-weight: 600; color: var(--text-primary); }
.no-credit { font-size: 12px; color: var(--text-secondary); }

.action-buttons {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.btn-buy {
  flex: 1;
  min-width: 140px;
  height: 46px;
  font-size: 15px;
  font-weight: 600;
}

.btn-cart, .btn-fav {
  height: 46px;
  font-size: 15px;
  border: 1px solid var(--border-color);
  font-weight: 500;

  &:hover { border-color: var(--primary); color: var(--primary); }
}

.reviews-section {
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  padding: 28px 32px;
  box-shadow: var(--shadow-md);
  border: 1px solid var(--border-color);
}

.review-item {
  padding: 18px 0;
  border-bottom: 1px solid #f1f5f9;

  &:last-child { border-bottom: none; }
}

.review-header {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 10px;
}

.review-meta {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.review-user { font-size: 14px; font-weight: 600; }
.review-time { font-size: 12px; color: var(--text-secondary); margin-left: auto; }
.review-content { font-size: 14px; color: var(--text-regular); line-height: 1.7; }

@media screen and (max-width: 768px) {
  .detail-main {
    flex-direction: column;
    padding: 20px;
    gap: 24px;
  }
  .image-gallery { width: 100%; }
  .main-image { height: 300px; }
  .book-title { font-size: 20px; }
  .price-main .price-value { font-size: 28px; }
  .action-buttons { flex-direction: column; }
  .btn-buy, .btn-cart, .btn-fav { width: 100%; }
}
</style>
