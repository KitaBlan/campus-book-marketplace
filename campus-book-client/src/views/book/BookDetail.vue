<template>
  <div class="book-detail page-container" v-loading="loading">
    <div v-if="!loading && book" class="detail-content">
      <!-- Breadcrumb -->
      <el-breadcrumb class="breadcrumb" separator="/">
        <el-breadcrumb-item :to="{ path: '/' }">首页</el-breadcrumb-item>
        <el-breadcrumb-item>{{ book.title }}</el-breadcrumb-item>
      </el-breadcrumb>

      <div class="detail-main">
        <!-- Image Gallery -->
        <div class="image-gallery">
          <div class="main-image">
            <el-image
              :src="currentImage || book.coverImage || ''"
              fit="contain"
              class="main-img"
            >
              <template #error>
                <div class="img-placeholder">
                  <el-icon :size="60"><Reading /></el-icon>
                  <span>暂无图片</span>
                </div>
              </template>
            </el-image>
          </div>
          <div class="thumbnail-strip" v-if="images.length > 1">
            <div
              v-for="(img, index) in images"
              :key="index"
              class="thumbnail"
              :class="{ active: currentImage === img }"
              @click="currentImage = img"
            >
              <el-image :src="img" fit="cover" />
            </div>
          </div>
        </div>

        <!-- Book Info -->
        <div class="book-info-section">
          <h1 class="book-title">{{ book.title }}</h1>
          <div class="book-meta-info">
            <div class="meta-row" v-if="book.author">
              <span class="meta-label">作者：</span>
              <span class="meta-value">{{ book.author }}</span>
            </div>
            <div class="meta-row" v-if="book.isbn">
              <span class="meta-label">ISBN：</span>
              <span class="meta-value">{{ book.isbn }}</span>
            </div>
            <div class="meta-row" v-if="book.categoryName">
              <span class="meta-label">分类：</span>
              <span class="meta-value">{{ book.categoryName }}</span>
            </div>
            <div class="meta-row">
              <span class="meta-label">品相：</span>
              <el-tag :type="conditionTagType">{{ conditionLabel }}</el-tag>
            </div>
          </div>

          <div class="price-section">
            <div class="selling-price">
              <span class="price-symbol">&yen;</span>
              <span class="price-value">{{ book.price }}</span>
            </div>
            <div class="original-price" v-if="book.originalPrice">
              原价 &yen;{{ book.originalPrice }}
            </div>
          </div>

          <div class="description-section" v-if="book.description">
            <h3 class="section-title">书籍描述</h3>
            <p class="description-text">{{ book.description }}</p>
          </div>

          <!-- Seller Card -->
          <div class="seller-card" v-if="sellerInfo">
            <div class="seller-header">
              <el-avatar :size="44" :src="sellerInfo.avatar || ''">
                {{ sellerInfo.nickname?.charAt(0) || sellerInfo.username?.charAt(0) || '?' }}
              </el-avatar>
              <div class="seller-detail">
                <span class="seller-name">{{ sellerInfo.nickname || sellerInfo.username }}</span>
                <div class="seller-credit">
                  <el-rate
                    v-if="sellerCredit > 0"
                    v-model="sellerCreditDisplay"
                    disabled
                    show-score
                    score-template="{value}分"
                    :max="5"
                  />
                  <span v-else class="no-credit">暂无信用评分</span>
                </div>
              </div>
            </div>
            <el-button
              v-if="!isOwner"
              type="warning"
              plain
              size="small"
              class="contact-btn"
              @click="contactSeller"
              :icon="ChatDotSquare"
            >
              联系卖家
            </el-button>
          </div>

          <!-- Status Badge -->
          <div class="status-badge" v-if="book.status !== 'approved'">
            <el-tag :type="book.status === 'sold' ? 'danger' : 'warning'" size="large">
              {{ book.status === 'sold' ? '已售出' : book.status === 'off_shelf' ? '已下架' : book.status === 'pending' ? '审核中' : book.status === 'rejected' ? '已驳回' : book.status }}
            </el-tag>
          </div>

          <!-- Action Buttons -->
          <div class="action-buttons" v-if="!isOwner && book.status === 'approved'">
            <el-button
              v-if="!userStore.isAdmin"
              type="primary"
              size="large"
              class="action-btn"
              @click="buyNow"
              :icon="ShoppingCart"
            >
              立即购买
            </el-button>
            <el-button
              v-if="!userStore.isAdmin"
              size="large"
              class="action-btn"
              @click="addToCartHandler"
              :icon="Plus"
            >
              加入购物车
            </el-button>
            <el-button
              v-if="!userStore.isAdmin"
              size="large"
              class="action-btn"
              @click="toggleFavorite"
            >
              <el-icon><StarFilled v-if="isFavorited" /><Star v-else /></el-icon>
              {{ isFavorited ? '已收藏' : '收藏' }}
            </el-button>
          </div>
          <div class="action-buttons" v-else-if="isOwner">
            <el-tag type="info" size="large">这是您发布的书籍</el-tag>
          </div>
        </div>
      </div>

      <!-- Reviews Section -->
      <div class="reviews-section" v-if="reviews.length > 0">
        <h3 class="section-title">用户评价</h3>
        <div class="review-list">
          <div v-for="review in reviews" :key="review.id" class="review-item">
            <div class="review-header">
              <el-avatar :size="32" :src="review.reviewerAvatar || ''">{{ review.reviewerName?.charAt(0) || '?' }}</el-avatar>
              <span class="review-user">{{ review.reviewerName || '用户' }}</span>
              <el-rate v-model="review.rating" disabled :max="5" size="small" />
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
import { Reading, ChatDotSquare, ShoppingCart, Plus, StarFilled, Star } from '@element-plus/icons-vue'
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

const isOwner = computed(() => {
  return userStore.isLoggedIn && book.value && userStore.userInfo?.id === book.value.userId
})

const images = computed(() => {
  const imgs = []
  if (book.value?.coverImage) imgs.push(book.value.coverImage)
  if (book.value?.imageUrls && Array.isArray(book.value.imageUrls)) {
    imgs.push(...book.value.imageUrls)
  }
  return imgs
})

const sellerCreditDisplay = computed({
  get: () => Math.round(sellerCredit.value / 20),
  set: () => {}
})

const conditionLabel = computed(() => {
  const map = { 1: '全新', 2: '几乎全新', 3: '良好', 4: '一般', 5: '较差' }
  return map[book.value?.conditionLevel] || '良好'
})

const conditionTagType = computed(() => {
  const map = { 1: 'success', 2: 'primary', 3: 'warning', 4: 'danger', 5: 'info' }
  return map[book.value?.conditionLevel] || 'warning'
})

onMounted(async () => {
  await fetchBook()
  if (userStore.isLoggedIn) {
    await checkFavoriteStatus()
  }
  await fetchReviews()
})

async function fetchBook() {
  loading.value = true
  try {
    const id = route.params.id
    const res = await getBookById(id)
    book.value = res.data
    if (images.value.length > 0) {
      currentImage.value = images.value[0]
    }
    sellerInfo.value = {
      nickname: res.data.sellerName,
      avatar: res.data.sellerAvatar,
      id: res.data.userId
    }
    sellerCredit.value = res.data.sellerCreditScore || 60
  } catch {
    ElMessage.error('获取书籍详情失败')
  } finally {
    loading.value = false
  }
}

async function checkFavoriteStatus() {
  try {
    const res = await checkFavorite(route.params.id)
    isFavorited.value = res.data === true
  } catch {
    isFavorited.value = false
  }
}

async function fetchReviews() {
  try {
    const res = await getUserReviews(book.value?.userId)
    reviews.value = res.data || []
  } catch {
    reviews.value = []
  }
}

async function toggleFavorite() {
  if (!userStore.isLoggedIn) {
    ElMessage.warning('请先登录')
    router.push('/login')
    return
  }
  try {
    if (isFavorited.value) {
      await removeFavorite(book.value.id)
      isFavorited.value = false
      ElMessage.success('已取消收藏')
    } else {
      await addFavorite(book.value.id)
      isFavorited.value = true
      ElMessage.success('已收藏')
    }
  } catch {
    ElMessage.error('操作失败')
  }
}

async function addToCartHandler() {
  if (!userStore.isLoggedIn) {
    ElMessage.warning('请先登录')
    router.push('/login')
    return
  }
  try {
    await addToCart(book.value.id)
    ElMessage.success('已加入购物车')
  } catch {
    ElMessage.error('加入购物车失败')
  }
}

async function buyNow() {
  if (!userStore.isLoggedIn) {
    ElMessage.warning('请先登录')
    router.push('/login')
    return
  }
  try {
    await createOrder({ bookId: book.value.id })
    ElMessage.success('下单成功')
    router.push('/orders')
  } catch {
    ElMessage.error('下单失败，请重试')
  }
}

function contactSeller() {
  if (!userStore.isLoggedIn) {
    ElMessage.warning('请先登录')
    router.push('/login')
    return
  }
  const sellerId = book.value?.userId
  if (sellerId) {
    router.push(`/chat/${sellerId}`)
  }
}

function formatDate(dateStr) {
  if (!dateStr) return ''
  return new Date(dateStr).toLocaleDateString('zh-CN')
}
</script>

<style scoped lang="scss">
.book-detail {
  min-height: 400px;
}

.breadcrumb {
  margin-bottom: 20px;
}

.detail-main {
  display: flex;
  gap: 32px;
  margin-bottom: 32px;
}

.image-gallery {
  width: 420px;
  flex-shrink: 0;
}

.main-image {
  width: 100%;
  height: 420px;
  background: #f5f5f5;
  border-radius: 8px;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--border-color);

  .main-img {
    width: 100%;
    height: 100%;
  }

  .img-placeholder {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 8px;
    color: var(--text-secondary);
  }
}

.thumbnail-strip {
  display: flex;
  gap: 8px;
  margin-top: 10px;
  overflow-x: auto;
}

.thumbnail {
  width: 64px;
  height: 64px;
  border-radius: 6px;
  overflow: hidden;
  cursor: pointer;
  border: 2px solid transparent;
  transition: border-color 0.2s;
  flex-shrink: 0;

  &.active {
    border-color: var(--primary-color);
  }

  &:hover {
    border-color: var(--primary-light);
  }
}

.book-info-section {
  flex: 1;
  min-width: 0;
}

.book-title {
  font-size: 24px;
  font-weight: 700;
  color: var(--text-primary);
  margin-bottom: 16px;
  line-height: 1.4;
}

.book-meta-info {
  margin-bottom: 20px;
}

.meta-row {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 10px;
  font-size: 14px;

  .meta-label {
    color: var(--text-secondary);
    flex-shrink: 0;
  }

  .meta-value {
    color: var(--text-regular);
  }
}

.status-badge {
  margin-bottom: 12px;
}

.price-section {
  display: flex;
  align-items: baseline;
  gap: 12px;
  padding: 16px;
  background: linear-gradient(135deg, #fff5f5, #fff);
  border-radius: 8px;
  margin-bottom: 20px;
}

.selling-price {
  display: flex;
  align-items: baseline;

  .price-symbol {
    font-size: 20px;
    color: #f56c6c;
    font-weight: 600;
  }

  .price-value {
    font-size: 32px;
    color: #f56c6c;
    font-weight: 700;
  }
}

.original-price {
  font-size: 14px;
  color: var(--text-placeholder);
  text-decoration: line-through;
}

.description-section {
  margin-bottom: 20px;
}

.section-title {
  font-size: 16px;
  font-weight: 600;
  margin-bottom: 12px;
  color: var(--text-primary);
}

.description-text {
  font-size: 14px;
  color: var(--text-regular);
  line-height: 1.6;
}

.seller-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px;
  background: #fafafa;
  border-radius: 8px;
  margin-bottom: 20px;
  border: 1px solid var(--border-color);
}

.seller-header {
  display: flex;
  align-items: center;
  gap: 12px;
}

.seller-detail {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.seller-name {
  font-size: 15px;
  font-weight: 500;
  color: var(--text-primary);
}

.seller-credit {
  .no-credit {
    font-size: 12px;
    color: var(--text-secondary);
  }
}

.action-buttons {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.action-btn {
  flex: 1;
  min-width: 140px;
}

.reviews-section {
  margin-top: 32px;
  padding: 20px;
  background: #fff;
  border-radius: 8px;
  border: 1px solid var(--border-color);
}

.review-item {
  padding: 16px 0;
  border-bottom: 1px solid #f5f5f5;

  &:last-child {
    border-bottom: none;
  }
}

.review-header {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
}

.review-user {
  font-size: 14px;
  font-weight: 500;
}

.review-time {
  font-size: 12px;
  color: var(--text-secondary);
  margin-left: auto;
}

.review-content {
  font-size: 14px;
  color: var(--text-regular);
  line-height: 1.6;
}

@media screen and (max-width: 768px) {
  .detail-main {
    flex-direction: column;
  }

  .image-gallery {
    width: 100%;
  }

  .main-image {
    height: 300px;
  }

  .book-title {
    font-size: 20px;
  }

  .action-buttons {
    flex-direction: column;
  }

  .action-btn {
    width: 100%;
  }
}
</style>
