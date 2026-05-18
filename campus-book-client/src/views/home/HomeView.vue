<template>
  <div class="home-view">
    <!-- Hero Section -->
    <section class="hero-section">
      <div class="hero-bg"></div>
      <div class="hero-content">
        <h1 class="hero-title">发现你的下一本好书</h1>
        <p class="hero-subtitle">在校园里买卖二手书籍，让知识流动起来</p>
        <div class="hero-search">
          <el-input
            v-model="searchForm.keyword"
            placeholder="搜索书名、作者、ISBN..."
            size="large"
            clearable
            class="hero-search-input"
            @keyup.enter="handleSearch"
          >
            <template #prefix>
              <el-icon :size="20"><Search /></el-icon>
            </template>
            <template #append>
              <el-button type="primary" @click="handleSearch" class="hero-search-btn">
                <el-icon><Search /></el-icon>
                <span>搜索</span>
              </el-button>
            </template>
          </el-input>
        </div>
        <div class="hero-stats">
          <div class="stat-item">
            <span class="stat-number">{{ total || 0 }}</span>
            <span class="stat-label">本书籍</span>
          </div>
          <div class="stat-divider"></div>
          <div class="stat-item">
            <span class="stat-number">{{ categories.length }}</span>
            <span class="stat-label">个分类</span>
          </div>
          <div class="stat-divider"></div>
          <div class="stat-item">
            <span class="stat-number">安全</span>
            <span class="stat-label">交易保障</span>
          </div>
        </div>
      </div>
    </section>

    <!-- Banner Carousel -->
    <div class="banner-carousel page-container" v-if="banners.length > 0">
      <el-carousel :interval="4000" arrow="always" height="280px" indicator-position="outside">
        <el-carousel-item v-for="b in banners" :key="b.id">
          <a :href="b.linkUrl || '#'" :target="b.linkUrl ? '_blank' : '_self'" class="banner-link">
            <el-image :src="b.coverImage" fit="cover" class="banner-img">
              <template #error>
                <div class="banner-placeholder">{{ b.title }}</div>
              </template>
            </el-image>
          </a>
        </el-carousel-item>
      </el-carousel>
    </div>

    <!-- Text Announcement -->
    <div class="announcement-bar page-container" v-if="textAnnouncements.length > 0">
      <div class="ann-bar-inner">
        <el-icon class="ann-icon"><Notification /></el-icon>
        <div class="ann-scroll">
          <span v-for="(a, i) in textAnnouncements" :key="a.id">
            <a v-if="a.linkUrl" :href="a.linkUrl" target="_blank" class="ann-link">{{ a.title }}</a>
            <span v-else>{{ a.title }}</span>
            <span v-if="i < textAnnouncements.length - 1" class="ann-sep">|</span>
          </span>
        </div>
      </div>
    </div>

    <!-- Popup Announcement -->
    <el-dialog v-model="popupVisible" :title="popupAnn?.title" width="480px" :close-on-click-modal="false">
      <div v-if="popupAnn" class="popup-body">{{ popupAnn.content }}</div>
      <template #footer>
        <el-checkbox v-model="popupNoMore">今日不再显示</el-checkbox>
        <el-button type="primary" @click="closePopup">我知道了</el-button>
      </template>
    </el-dialog>

    <div class="page-container">
      <!-- Category Tabs -->
      <div class="category-section" v-loading="categoriesLoading">
        <div class="section-header">
          <span class="section-title">书籍分类</span>
        </div>
        <div class="category-list">
          <button
            :class="['category-btn', { active: selectedCategory === null }]"
            @click="selectCategory(null)"
          >
            全部
          </button>
          <button
            v-for="cat in categories"
            :key="cat.id"
            :class="['category-btn', { active: selectedCategory === cat.id }]"
            @click="selectCategory(cat.id)"
          >
            {{ cat.name }}
          </button>
        </div>
      </div>

      <!-- Filters -->
      <div class="filter-section">
        <div class="filter-row">
          <div class="filter-item">
            <span class="filter-label">品相</span>
            <el-select v-model="filterForm.conditionLevel" placeholder="全部" clearable style="width: 130px" @change="fetchBooks">
              <el-option label="全部" value="" />
              <el-option label="全新" :value="1" />
              <el-option label="几乎全新" :value="2" />
              <el-option label="良好" :value="3" />
              <el-option label="一般" :value="4" />
              <el-option label="较差" :value="5" />
            </el-select>
          </div>
          <div class="filter-item">
            <span class="filter-label">价格</span>
            <el-input v-model="filterForm.minPrice" placeholder="最低" style="width: 100px" size="default" />
            <span class="price-sep">-</span>
            <el-input v-model="filterForm.maxPrice" placeholder="最高" style="width: 100px" size="default" />
          </div>
          <div class="filter-item">
            <span class="filter-label">排序</span>
            <el-select v-model="filterForm.sortBy" placeholder="默认排序" style="width: 160px" @change="fetchBooks">
              <el-option label="默认排序" value="" />
              <el-option label="价格低→高" value="price_asc" />
              <el-option label="价格高→低" value="price_desc" />
              <el-option label="最新发布" value="newest" />
              <el-option label="最受欢迎" value="popular" />
            </el-select>
          </div>
          <el-button class="btn-reset" @click="resetFilters">重置筛选</el-button>
        </div>
      </div>

      <!-- Book Grid -->
      <div class="books-section">
        <div v-if="loading" class="skeleton-grid">
          <el-row :gutter="20">
            <el-col :xs="12" :sm="8" :md="6" v-for="i in 8" :key="i">
              <div class="skeleton-card">
                <el-skeleton animated>
                  <template #template>
                    <el-skeleton-item variant="image" style="width: 100%; height: 200px; border-radius: 12px;" />
                    <div style="padding: 12px">
                      <el-skeleton-item variant="h3" style="width: 80%; margin-bottom: 8px" />
                      <el-skeleton-item variant="text" style="width: 50%; margin-bottom: 8px" />
                      <el-skeleton-item variant="text" style="width: 60%" />
                    </div>
                  </template>
                </el-skeleton>
              </div>
            </el-col>
          </el-row>
        </div>

        <div v-else-if="books.length === 0" class="empty-state">
          <el-empty description="暂无书籍，换个关键词试试吧">
            <template #image>
              <div class="empty-illustration">
                <svg viewBox="0 0 120 120" fill="none" xmlns="http://www.w3.org/2000/svg">
                  <rect x="20" y="10" width="80" height="100" rx="4" fill="#e2e8f0" />
                  <rect x="28" y="20" width="64" height="8" rx="2" fill="#cbd5e1" />
                  <rect x="28" y="34" width="40" height="6" rx="2" fill="#cbd5e1" />
                  <rect x="28" y="46" width="52" height="50" rx="2" fill="#f1f5f9" />
                </svg>
              </div>
            </template>
          </el-empty>
        </div>

        <div v-else>
          <el-row :gutter="[20, 24]">
            <el-col :xs="12" :sm="8" :md="6" v-for="book in books" :key="book.id">
              <BookCard :book="book" :is-favorited="favoritedIds.has(book.id)" @favorite-toggle="handleFavoriteToggle" />
            </el-col>
          </el-row>

          <div class="pagination-wrapper" v-if="total > pageSize">
            <el-pagination
              v-model:current-page="page"
              :page-size="pageSize"
              :total="total"
              layout="total, prev, pager, next, jumper"
              @current-change="handlePageChange"
            />
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Search, Notification } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import BookCard from '@/components/BookCard.vue'
import { getBooks } from '@/api/book'
import { getCategories } from '@/api/admin'
import { getAnnouncements } from '@/api/announcement'
import { addFavorite, removeFavorite, getFavorites } from '@/api/favorite'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const books = ref([])
const categories = ref([])
const categoriesLoading = ref(false)
const loading = ref(false)
const total = ref(0)
const page = ref(1)
const pageSize = ref(12)
const selectedCategory = ref(null)
const favoritedIds = ref(new Set())
const announcements = ref([])

const banners = computed(() => announcements.value.filter(a => a.type === 'banner' && a.status === 1).sort((a, b) => (b.sortOrder || 0) - (a.sortOrder || 0)))
const textAnnouncements = computed(() => announcements.value.filter(a => a.type === 'text' && a.status === 1).sort((a, b) => (b.sortOrder || 0) - (a.sortOrder || 0)))
const popupAnn = computed(() => announcements.value.filter(a => a.type === 'popup' && a.status === 1).sort((a, b) => (b.sortOrder || 0) - (a.sortOrder || 0))[0] || null)
const popupVisible = ref(false)
const popupNoMore = ref(false)

const searchForm = reactive({ keyword: route.query.keyword || '' })
const filterForm = reactive({ conditionLevel: '', minPrice: '', maxPrice: '', sortBy: '' })

onMounted(() => {
  fetchCategories()
  fetchBooks()
  fetchAnnouncements()
  if (userStore.isLoggedIn) fetchFavoritedIds()
})

async function fetchAnnouncements() {
  try { const res = await getAnnouncements(); announcements.value = res.data || [] } catch { announcements.value = [] }
  if (popupAnn.value && !sessionStorage.getItem('popup_dismissed_' + popupAnn.value.id)) {
    setTimeout(() => { popupVisible.value = true }, 800)
  }
}

function closePopup() {
  popupVisible.value = false
  if (popupNoMore.value && popupAnn.value) {
    sessionStorage.setItem('popup_dismissed_' + popupAnn.value.id, '1')
  }
}

async function fetchCategories() {
  categoriesLoading.value = true
  try { const res = await getCategories(); categories.value = res.data || [] } catch { categories.value = [] }
  finally { categoriesLoading.value = false }
}

async function fetchBooks() {
  loading.value = true
  try {
    const params = { page: page.value, pageSize: pageSize.value }
    if (searchForm.keyword) params.keyword = searchForm.keyword
    if (selectedCategory.value) params.categoryId = selectedCategory.value
    if (filterForm.conditionLevel) params.conditionLevel = filterForm.conditionLevel
    if (filterForm.minPrice) params.minPrice = filterForm.minPrice
    if (filterForm.maxPrice) params.maxPrice = filterForm.maxPrice
    if (filterForm.sortBy) params.sortBy = filterForm.sortBy

    const res = await getBooks(params)
    const data = res.data
    if (Array.isArray(data)) { books.value = data; total.value = data.length }
    else if (data.records) { books.value = data.records; total.value = data.total || 0 }
    else { books.value = []; total.value = 0 }
  } catch { books.value = []; total.value = 0 }
  finally { loading.value = false }
}

function handleSearch() { page.value = 1; fetchBooks() }
function selectCategory(id) { selectedCategory.value = id; page.value = 1; fetchBooks() }

function resetFilters() {
  filterForm.conditionLevel = ''; filterForm.minPrice = ''; filterForm.maxPrice = ''; filterForm.sortBy = ''
  searchForm.keyword = ''; selectedCategory.value = null
  page.value = 1; fetchBooks()
}

function handlePageChange(newPage) { page.value = newPage; fetchBooks(); window.scrollTo({ top: 0, behavior: 'smooth' }) }

async function fetchFavoritedIds() {
  try {
    const res = await getFavorites({ page: 1, pageSize: 1000 })
    const data = res.data
    const items = data?.records || (Array.isArray(data) ? data : [])
    favoritedIds.value = new Set()
    items.forEach(item => favoritedIds.value.add(item.id))
  } catch { /* ignore */ }
}

async function handleFavoriteToggle(bookId) {
  if (!userStore.isLoggedIn) { ElMessage.warning('请先登录'); router.push('/login'); return }
  try {
    if (favoritedIds.value.has(bookId)) {
      await removeFavorite(bookId); favoritedIds.value.delete(bookId); ElMessage.success('已取消收藏')
    } else {
      await addFavorite(bookId); favoritedIds.value.add(bookId); ElMessage.success('已收藏')
    }
  } catch { ElMessage.error('操作失败') }
}
</script>

<style scoped lang="scss">
/* ===== Hero ===== */
.hero-section {
  position: relative;
  padding: 64px 20px 56px;
  text-align: center;
  overflow: hidden;
}

.hero-bg {
  position: absolute;
  inset: 0;
  background: linear-gradient(135deg, #eef2ff 0%, #f5f3ff 40%, #fdf2f8 70%, #f0f9ff 100%);
  z-index: -2;

  &::after {
    content: '';
    position: absolute;
    top: -50%;
    right: -20%;
    width: 600px;
    height: 600px;
    border-radius: 50%;
    background: radial-gradient(circle, rgba(99, 102, 241, 0.08) 0%, transparent 70%);
  }

  &::before {
    content: '';
    position: absolute;
    bottom: -30%;
    left: -10%;
    width: 500px;
    height: 500px;
    border-radius: 50%;
    background: radial-gradient(circle, rgba(168, 85, 247, 0.06) 0%, transparent 70%);
  }
}

.hero-content {
  position: relative;
  z-index: 1;
  max-width: 640px;
  margin: 0 auto;
}

.hero-title {
  font-size: 40px;
  font-weight: 800;
  color: var(--text-primary);
  margin-bottom: 12px;
  letter-spacing: -0.5px;
  background: var(--primary-gradient);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
  background-clip: text;
}

.hero-subtitle {
  font-size: 17px;
  color: var(--text-secondary);
  margin-bottom: 32px;
  line-height: 1.6;
}

.hero-search {
  margin-bottom: 32px;

  .hero-search-input {
    :deep(.el-input__wrapper) {
      border-radius: 50px !important;
      padding: 6px 20px;
      box-shadow: var(--shadow-lg);
      border: 2px solid transparent;
      transition: all 0.3s;

      &:hover, &:focus-within {
        border-color: var(--primary);
        box-shadow: 0 8px 30px rgba(99, 102, 241, 0.15);
      }
    }

    :deep(.el-input-group__append) {
      border-radius: 0 50px 50px 0;
      background: transparent;
      border: none;
      padding: 0 6px 0 0;
    }

    .hero-search-btn {
      border-radius: 50px !important;
      padding: 12px 24px;
      font-weight: 600;
    }
  }
}

.hero-stats {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 32px;
}

.stat-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;

  .stat-number {
    font-size: 24px;
    font-weight: 700;
    color: var(--primary);
  }

  .stat-label {
    font-size: 12px;
    color: var(--text-secondary);
    text-transform: uppercase;
    letter-spacing: 0.5px;
  }
}

.stat-divider {
  width: 1px;
  height: 32px;
  background: var(--border-color);
}

/* ===== Banner ===== */
.banner-carousel {
  padding-bottom: 0;

  :deep(.el-carousel__container) { border-radius: var(--radius-lg); overflow: hidden; }
  :deep(.el-carousel__arrow) {
    background: rgba(255, 255, 255, 0.9);
    backdrop-filter: blur(8px);
    border-radius: 50%;
    width: 40px; height: 40px;
    transition: all 0.3s;

    &:hover { background: #fff; box-shadow: var(--shadow-md); }
  }
  :deep(.el-carousel__indicator) { margin: 12px 4px; }
}

.banner-link { display: block; width: 100%; height: 100%; }
.banner-img { width: 100%; height: 280px; }
.banner-placeholder {
  width: 100%; height: 280px;
  display: flex; align-items: center; justify-content: center;
  background: var(--primary-gradient);
  color: #fff; font-size: 22px; font-weight: 700;
}

/* ===== Announcement Bar ===== */
.announcement-bar { padding-top: 0; padding-bottom: 0; }
.ann-bar-inner {
  display: flex; align-items: center; gap: 10px;
  padding: 10px 18px;
  background: linear-gradient(135deg, rgba(99, 102, 241, 0.06), rgba(168, 85, 247, 0.04));
  border: 1px solid rgba(99, 102, 241, 0.12);
  border-radius: var(--radius-sm);
  overflow: hidden;
  font-size: 13px;

  .ann-icon { color: var(--primary); font-size: 16px; flex-shrink: 0; }
  .ann-scroll { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; color: var(--text-regular); }
  .ann-sep { color: var(--border-color); margin: 0 10px; }
  .ann-link { color: var(--primary); font-weight: 500; &:hover { text-decoration: underline; } }
}

.popup-body { line-height: 1.8; font-size: 14px; color: var(--text-regular); white-space: pre-wrap; }

/* ===== Category ===== */
.category-section {
  margin-bottom: 20px;
}

.category-list {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.category-btn {
  padding: 8px 20px;
  border: 1px solid var(--border-color);
  border-radius: 50px;
  background: var(--bg-white);
  color: var(--text-regular);
  font-size: 14px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.25s;
  white-space: nowrap;

  &:hover {
    border-color: var(--primary);
    color: var(--primary);
    background: rgba(99, 102, 241, 0.04);
  }

  &.active {
    background: var(--primary-gradient);
    color: #fff;
    border-color: transparent;
    box-shadow: 0 4px 12px rgba(99, 102, 241, 0.3);
  }
}

/* ===== Filters ===== */
.filter-section {
  margin-bottom: 24px;
  padding: 16px 20px;
  background: var(--bg-white);
  border-radius: var(--radius-md);
  border: 1px solid var(--border-color);
}

.filter-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 20px;
}

.filter-item {
  display: flex;
  align-items: center;
  gap: 8px;

  .filter-label {
    font-size: 13px;
    font-weight: 600;
    color: var(--text-secondary);
    white-space: nowrap;
  }

  .price-sep { color: var(--text-placeholder); font-weight: 500; }
}

.btn-reset {
  border-color: var(--border-color);
  color: var(--text-secondary);
  font-weight: 500;
  transition: all 0.2s;

  &:hover { border-color: var(--primary); color: var(--primary); }
}

/* ===== Books ===== */
.books-section { min-height: 300px; }

.skeleton-grid .skeleton-card {
  border-radius: var(--radius-md);
  overflow: hidden;
  background: var(--bg-white);
}

.empty-state { padding: 80px 0; }
.empty-illustration { width: 120px; margin: 0 auto; }

.pagination-wrapper {
  display: flex;
  justify-content: center;
  margin-top: 40px;
  padding: 20px 0;
}

@media screen and (max-width: 768px) {
  .hero-section { padding: 40px 16px 36px; }
  .hero-title { font-size: 28px; }
  .hero-subtitle { font-size: 15px; }
  .hero-stats { gap: 20px; }
  .stat-item .stat-number { font-size: 20px; }
  .filter-row { gap: 12px; }
  .filter-item { width: 100%; }
  .banner-carousel :deep(.el-carousel__container) { height: 180px !important; }
}
</style>
