<template>
  <div class="home-view page-container">
    <!-- Search Bar -->
    <div class="search-section">
      <div class="search-bar">
        <el-input
          v-model="searchForm.keyword"
          placeholder="搜索书籍名称、作者..."
          size="large"
          clearable
          class="search-input"
          @keyup.enter="handleSearch"
        >
          <template #prefix>
            <el-icon><Search /></el-icon>
          </template>
        </el-input>
        <el-button type="primary" size="large" @click="handleSearch" :icon="Search">搜索</el-button>
      </div>
    </div>

    <!-- Banner Carousel -->
    <div class="banner-carousel" v-if="banners.length > 0">
      <el-carousel :interval="4000" arrow="always" height="240px">
        <el-carousel-item v-for="b in banners" :key="b.id">
          <a :href="b.linkUrl || '#'" :target="b.linkUrl ? '_blank' : '_self'" class="banner-link">
            <el-image :src="b.coverImage" fit="cover" class="banner-img">
              <template #error><div class="banner-placeholder">{{ b.title }}</div></template>
            </el-image>
          </a>
        </el-carousel-item>
      </el-carousel>
    </div>

    <!-- Text Announcement Bar -->
    <div class="announcement-bar" v-if="textAnnouncements.length > 0">
      <el-icon class="ann-icon"><Notification /></el-icon>
      <div class="ann-scroll">
        <span v-for="(a, i) in textAnnouncements" :key="a.id">
          📢
          <a v-if="a.linkUrl" :href="a.linkUrl" target="_blank" class="ann-link">{{ a.title }}</a>
          <span v-else>{{ a.title }}</span>
          <span v-if="i < textAnnouncements.length - 1" class="ann-sep"> | </span>
        </span>
      </div>
    </div>

    <!-- Popup Announcement -->
    <el-dialog v-model="popupVisible" :title="popupAnn?.title" width="480px" :close-on-click-modal="false">
      <div v-if="popupAnn" v-html="popupAnn.content" class="popup-body"></div>
      <template #footer>
        <el-checkbox v-model="popupNoMore">今日不再显示</el-checkbox>
        <el-button type="primary" @click="closePopup">我知道了</el-button>
      </template>
    </el-dialog>

    <!-- Category Tabs -->
    <div class="category-section" v-loading="categoriesLoading">
      <el-tag
        :type="selectedCategory === null ? 'primary' : 'info'"
        :effect="selectedCategory === null ? 'dark' : 'plain'"
        @click="selectCategory(null)"
        class="category-tag"
      >
        全部
      </el-tag>
      <el-tag
        v-for="cat in categories"
        :key="cat.id"
        :type="selectedCategory === cat.id ? 'primary' : 'info'"
        :effect="selectedCategory === cat.id ? 'dark' : 'plain'"
        @click="selectCategory(cat.id)"
        class="category-tag"
      >
        {{ cat.name }}
      </el-tag>
    </div>

    <!-- Filters -->
    <div class="filter-section">
      <div class="filter-row">
        <div class="filter-item">
          <span class="filter-label">品相：</span>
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
          <span class="filter-label">价格：</span>
          <el-input v-model="filterForm.minPrice" placeholder="最低价" style="width: 100px" size="default" />
          <span class="price-separator">-</span>
          <el-input v-model="filterForm.maxPrice" placeholder="最高价" style="width: 100px" size="default" />
        </div>
        <div class="filter-item">
          <span class="filter-label">排序：</span>
          <el-select v-model="filterForm.sortBy" placeholder="默认排序" style="width: 160px" @change="fetchBooks">
            <el-option label="默认排序" value="" />
            <el-option label="价格从低到高" value="price_asc" />
            <el-option label="价格从高到低" value="price_desc" />
            <el-option label="最新发布" value="newest" />
            <el-option label="最受欢迎" value="popular" />
          </el-select>
        </div>
        <el-button @click="resetFilters" size="default">重置筛选</el-button>
      </div>
    </div>

    <!-- Book Grid -->
    <div class="books-section">
      <div v-if="loading" class="skeleton-grid">
        <el-row :gutter="20">
          <el-col :xs="12" :sm="8" :md="6" v-for="i in 8" :key="i">
            <el-card shadow="never" class="skeleton-card">
              <el-skeleton animated>
                <template #template>
                  <el-skeleton-item variant="image" style="width: 100%; height: 200px" />
                  <div style="padding: 12px">
                    <el-skeleton-item variant="h3" style="width: 80%; margin-bottom: 8px" />
                    <el-skeleton-item variant="text" style="width: 50%; margin-bottom: 8px" />
                    <el-skeleton-item variant="text" style="width: 60%" />
                  </div>
                </template>
              </el-skeleton>
            </el-card>
          </el-col>
        </el-row>
      </div>

      <div v-else-if="books.length === 0" class="empty-state">
        <el-empty description="暂无书籍" />
      </div>

      <div v-else>
        <el-row :gutter="[20, 20]">
          <el-col :xs="12" :sm="8" :md="6" v-for="book in books" :key="book.id">
            <BookCard :book="book" :is-favorited="favoritedIds.has(book.id)" @favorite-toggle="handleFavoriteToggle" />
          </el-col>
        </el-row>

        <div class="pagination-wrapper" v-if="total > 0">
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

const searchForm = reactive({
  keyword: route.query.keyword || ''
})

const filterForm = reactive({
  conditionLevel: '',
  minPrice: '',
  maxPrice: '',
  sortBy: ''
})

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
  try {
    const res = await getCategories()
    categories.value = res.data || []
  } catch {
    categories.value = []
  } finally {
    categoriesLoading.value = false
  }
}

async function fetchBooks() {
  loading.value = true
  try {
    const params = {
      page: page.value,
      pageSize: pageSize.value
    }
    if (searchForm.keyword) params.keyword = searchForm.keyword
    if (selectedCategory.value) params.categoryId = selectedCategory.value
    if (filterForm.conditionLevel) params.conditionLevel = filterForm.conditionLevel
    if (filterForm.minPrice) params.minPrice = filterForm.minPrice
    if (filterForm.maxPrice) params.maxPrice = filterForm.maxPrice
    if (filterForm.sortBy) params.sortBy = filterForm.sortBy

    const res = await getBooks(params)
    const data = res.data
    if (Array.isArray(data)) {
      books.value = data
      total.value = data.length
    } else if (data.records) {
      books.value = data.records
      total.value = data.total || 0
    } else {
      books.value = []
      total.value = 0
    }
  } catch {
    books.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  page.value = 1
  fetchBooks()
}

function selectCategory(id) {
  selectedCategory.value = id
  page.value = 1
  fetchBooks()
}

function resetFilters() {
  filterForm.conditionLevel = ''
  filterForm.minPrice = ''
  filterForm.maxPrice = ''
  filterForm.sortBy = ''
  searchForm.keyword = ''
  selectedCategory.value = null
  page.value = 1
  fetchBooks()
}

function handlePageChange(newPage) {
  page.value = newPage
  fetchBooks()
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

async function fetchFavoritedIds() {
  try {
    const res = await getFavorites()
    const data = res.data
    const items = data?.records || (Array.isArray(data) ? data : [])
    favoritedIds.value = new Set()
    items.forEach(item => favoritedIds.value.add(item.id))
  } catch { /* ignore */ }
}

async function handleFavoriteToggle(bookId) {
  if (!userStore.isLoggedIn) {
    ElMessage.warning('请先登录')
    router.push('/login')
    return
  }

  try {
    if (favoritedIds.value.has(bookId)) {
      await removeFavorite(bookId)
      favoritedIds.value.delete(bookId)
      ElMessage.success('已取消收藏')
    } else {
      await addFavorite(bookId)
      favoritedIds.value.add(bookId)
      ElMessage.success('已收藏')
    }
  } catch {
    ElMessage.error('操作失败')
  }
}
</script>

<style scoped lang="scss">
.home-view {
  padding-top: 16px;
}

.search-section {
  margin-bottom: 20px;
}

.search-bar {
  display: flex;
  gap: 12px;
  max-width: 600px;
  margin: 0 auto;

  .search-input {
    flex: 1;
  }
}

.category-section {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 20px;
  padding-bottom: 16px;
  border-bottom: 1px solid var(--border-color);
  overflow-x: auto;

  .category-tag {
    cursor: pointer;
    flex-shrink: 0;
  }
}

.filter-section {
  margin-bottom: 20px;
}

.filter-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 16px;
}

.filter-item {
  display: flex;
  align-items: center;
  gap: 6px;

  .filter-label {
    font-size: 14px;
    color: var(--text-secondary);
    white-space: nowrap;
  }

  .price-separator {
    color: var(--text-placeholder);
  }
}

.books-section {
  min-height: 300px;
}

.skeleton-grid {
  .skeleton-card {
    border-radius: 8px;
    overflow: hidden;
  }
}

.empty-state {
  padding: 60px 0;
}

.banner-carousel { margin-bottom: 20px; border-radius: 10px; overflow: hidden; }
.banner-link { display: block; width: 100%; height: 100%; }
.banner-img { width: 100%; height: 240px; }
.banner-placeholder { width: 100%; height: 240px; display: flex; align-items: center; justify-content: center; background: linear-gradient(135deg, #667eea, #764ba2); color: #fff; font-size: 24px; font-weight: 600; }
.announcement-bar { display: flex; align-items: center; gap: 8px; padding: 10px 16px; margin-bottom: 16px; background: #ecf5ff; border-radius: 6px; font-size: 13px; color: #409eff; overflow: hidden; .ann-icon { font-size: 16px; flex-shrink: 0; } .ann-scroll { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; } .ann-sep { color: #c0c4cc; margin: 0 8px; } .ann-link { color: #409eff; text-decoration: none; &:hover { text-decoration: underline; } } }
.popup-body { line-height: 1.8; font-size: 14px; }

.pagination-wrapper {
  display: flex;
  justify-content: center;
  margin-top: 30px;
  padding: 20px 0;
}

@media screen and (max-width: 768px) {
  .filter-row {
    gap: 10px;
  }

  .filter-item {
    width: 100%;
  }
}
</style>
