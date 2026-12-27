<template>
  <div class="page list-page">
    <div class="list-head">
      <div>
        <h1 class="page-title serif">{{ t('bookList.title') }}</h1>
        <p class="page-sub">
          {{ t('bookList.foundPrefix') }} <strong>{{ total }}</strong> {{ t('bookList.foundSuffix') }}
          <span v-if="filters.keyword">{{ t('bookList.keywordTag', { keyword: filters.keyword }) }}</span>
        </p>
      </div>
      <div class="sort-tabs">
        <button v-for="s in sorts" :key="s.value" :class="{ active: filters.sort === s.value }" @click="changeSort(s.value)">
          {{ s.label }}
        </button>
      </div>
    </div>

    <div class="layout">
      <aside class="filters card">
        <div class="filter-head">
          <span>{{ t('bookList.filterTitle') }}</span>
          <button class="reset" @click="reset">{{ t('common.reset') }}</button>
        </div>

        <div class="filter-block">
          <label>{{ t('bookList.categoryLabel') }}</label>
          <div class="cat-list">
            <div :class="['cat-item', { active: !filters.categoryId }]" @click="setCategory(null)">
              {{ t('bookList.allCategories') }}
            </div>
            <div v-for="cat in categories" :key="cat.id" class="cat-group">
              <div :class="['cat-item', { active: filters.categoryId === cat.id }]" @click="setCategory(cat.id)">
                {{ cat.name }}
              </div>
              <div class="sub-cats">
                <span v-for="child in cat.children" :key="child.id"
                  :class="{ active: filters.categoryId === child.id }" @click="setCategory(child.id)">
                  {{ child.name }}
                </span>
              </div>
            </div>
          </div>
        </div>

        <div class="filter-block">
          <label>{{ t('bookList.majorLabel') }}</label>
          <el-input v-model="filters.major" :placeholder="t('bookList.majorPlaceholder')" clearable size="default" />
          <el-input v-model="filters.course" :placeholder="t('bookList.coursePlaceholder')" clearable size="default" class="mt8" />
        </div>

        <div class="filter-block">
          <label>{{ t('bookList.isbnLabel') }}</label>
          <el-input v-model="filters.isbn" :placeholder="t('bookList.isbnPlaceholder')" clearable size="default" />
        </div>

        <div class="filter-block">
          <label>{{ t('bookList.priceLabel') }}</label>
          <div class="price-range">
            <el-input-number v-model="filters.minPrice" :min="0" :max="9999" :controls="false" :placeholder="t('bookList.priceMin')" />
            <span>—</span>
            <el-input-number v-model="filters.maxPrice" :min="0" :max="9999" :controls="false" :placeholder="t('bookList.priceMax')" />
          </div>
        </div>

        <div class="filter-block">
          <label>{{ t('bookList.conditionLabel') }}</label>
          <el-select v-model="filters.conditionLevel" :placeholder="t('bookList.unlimited')" clearable size="default">
            <el-option v-for="i in 5" :key="i" :label="t('bookList.conditionAtLeast', { level: i })" :value="i" />
          </el-select>
        </div>

        <el-button type="primary" class="apply" @click="applyFilters">{{ t('bookList.apply') }}</el-button>
      </aside>

      <section class="results">
        <div v-if="activeChips.length" class="chips">
          <el-tag v-for="chip in activeChips" :key="chip.key" closable @close="clearChip(chip.key)" effect="plain">
            {{ chip.label }}
          </el-tag>
        </div>

        <div v-loading="loading" class="grid">
          <BookCard v-for="book in books" :key="book.id" :book="book" />
        </div>
        <el-empty v-if="!loading && !books.length" :description="t('bookList.empty')">
          <el-button type="primary" plain @click="reset">{{ t('bookList.clearFilters') }}</el-button>
        </el-empty>

        <div class="pager" v-if="total > size">
          <el-pagination background layout="prev, pager, next" :total="total" :page-size="size"
            :current-page="filters.page" @current-change="changePage" />
        </div>
      </section>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import api from '@/api'
import BookCard from '@/components/BookCard.vue'

const route = useRoute()
const router = useRouter()
const { t } = useI18n()
const categories = ref([])
const books = ref([])
const total = ref(0)
const loading = ref(false)
const size = 12

const sorts = computed(() => [
  { label: t('bookList.sortLatest'), value: 'latest' },
  { label: t('bookList.sortPriceAsc'), value: 'price_asc' },
  { label: t('bookList.sortPriceDesc'), value: 'price_desc' },
  { label: t('bookList.sortPopular'), value: 'popular' }
])

const filters = reactive({
  keyword: '',
  categoryId: null,
  major: '',
  course: '',
  isbn: '',
  minPrice: null,
  maxPrice: null,
  conditionLevel: null,
  sort: 'latest',
  page: 1
})

const activeChips = computed(() => {
  const chips = []
  if (filters.keyword) chips.push({ key: 'keyword', label: t('bookList.chipKeyword', { value: filters.keyword }) })
  if (filters.categoryId) chips.push({ key: 'categoryId', label: t('bookList.chipCategory', { value: categoryName(filters.categoryId) }) })
  if (filters.major) chips.push({ key: 'major', label: t('bookList.chipMajor', { value: filters.major }) })
  if (filters.course) chips.push({ key: 'course', label: t('bookList.chipCourse', { value: filters.course }) })
  if (filters.isbn) chips.push({ key: 'isbn', label: t('bookList.chipIsbn', { value: filters.isbn }) })
  if (filters.minPrice || filters.maxPrice) chips.push({ key: 'price', label: t('bookList.chipPrice', { min: filters.minPrice ?? 0, max: filters.maxPrice ?? t('bookList.unlimited') }) })
  if (filters.conditionLevel) chips.push({ key: 'conditionLevel', label: t('bookList.conditionAtLeast', { level: filters.conditionLevel }) })
  return chips
})

function categoryName(id) {
  for (const cat of categories.value) {
    if (cat.id === id) return cat.name
    const child = cat.children?.find((c) => c.id === id)
    if (child) return child.name
  }
  return t('common.all')
}

function syncFromQuery() {
  const q = route.query
  filters.keyword = q.keyword || ''
  filters.categoryId = q.categoryId ? Number(q.categoryId) : null
  filters.major = q.major || ''
  filters.course = q.course || ''
  filters.isbn = q.isbn || ''
  filters.sort = q.sort || 'latest'
  filters.page = q.page ? Number(q.page) : 1
  filterConditionsFromQuery()
}

function filterConditionsFromQuery() {
  const q = route.query
  filters.minPrice = q.minPrice ? Number(q.minPrice) : null
  filters.maxPrice = q.maxPrice ? Number(q.maxPrice) : null
  filters.conditionLevel = q.conditionLevel ? Number(q.conditionLevel) : null
}

async function fetchBooks() {
  loading.value = true
  try {
    const data = await api.books({
      keyword: filters.keyword || undefined,
      categoryId: filters.categoryId || undefined,
      major: filters.major || undefined,
      course: filters.course || undefined,
      isbn: filters.isbn || undefined,
      minPrice: filters.minPrice ?? undefined,
      maxPrice: filters.maxPrice ?? undefined,
      conditionLevel: filters.conditionLevel ?? undefined,
      sort: filters.sort,
      page: filters.page,
      size
    })
    books.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

function pushQuery() {
  const query = {}
  if (filters.keyword) query.keyword = filters.keyword
  if (filters.categoryId) query.categoryId = filters.categoryId
  if (filters.major) query.major = filters.major
  if (filters.course) query.course = filters.course
  if (filters.isbn) query.isbn = filters.isbn
  if (filters.minPrice) query.minPrice = filters.minPrice
  if (filters.maxPrice) query.maxPrice = filters.maxPrice
  if (filters.conditionLevel) query.conditionLevel = filters.conditionLevel
  if (filters.sort !== 'latest') query.sort = filters.sort
  if (filters.page > 1) query.page = filters.page
  router.push({ path: '/books', query })
}

function applyFilters() {
  filters.page = 1
  pushQuery()
}

function setCategory(id) {
  filters.categoryId = id
  filters.page = 1
  pushQuery()
}

function changeSort(value) {
  filters.sort = value
  filters.page = 1
  pushQuery()
}

function changePage(page) {
  filters.page = page
  pushQuery()
}

function reset() {
  filters.keyword = ''
  filters.categoryId = null
  filters.major = ''
  filters.course = ''
  filters.isbn = ''
  filters.minPrice = null
  filters.maxPrice = null
  filters.conditionLevel = null
  filters.sort = 'latest'
  filters.page = 1
  router.push({ path: '/books' })
}

function clearChip(key) {
  if (key === 'price') {
    filters.minPrice = null
    filters.maxPrice = null
  } else if (key === 'categoryId') {
    filters.categoryId = null
  } else {
    filters[key] = key === 'conditionLevel' ? null : ''
  }
  filters.page = 1
  pushQuery()
}

watch(() => route.query, () => {
  syncFromQuery()
  fetchBooks()
}, { deep: true })

onMounted(async () => {
  categories.value = await api.categories()
  syncFromQuery()
  fetchBooks()
})
</script>

<style scoped>
.list-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 20px;
}

.sort-tabs {
  display: flex;
  gap: 6px;
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 999px;
  padding: 4px;
}

.sort-tabs button {
  border: none;
  background: transparent;
  padding: 7px 14px;
  border-radius: 999px;
  font-size: 13px;
  color: var(--muted);
  cursor: pointer;
}

.sort-tabs button.active {
  background: var(--brand);
  color: #fff;
  font-weight: 600;
}

.layout {
  display: flex;
  gap: 22px;
  align-items: flex-start;
}

.filters {
  width: 264px;
  flex-shrink: 0;
  padding: 18px;
  position: sticky;
  top: 92px;
}

.filter-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-weight: 700;
  margin-bottom: 14px;
}

.reset {
  border: none;
  background: none;
  color: var(--muted);
  font-size: 12px;
  cursor: pointer;
}

.filter-block {
  padding: 12px 0;
  border-top: 1px dashed var(--line);
}

.filter-block label {
  display: block;
  font-size: 12px;
  color: var(--muted);
  margin-bottom: 8px;
  font-weight: 600;
}

.cat-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  max-height: 300px;
  overflow: auto;
}

.cat-item {
  font-size: 13px;
  padding: 5px 8px;
  border-radius: 8px;
  cursor: pointer;
  color: #43525c;
}

.cat-item:hover {
  background: var(--brand-soft);
}

.cat-item.active {
  background: var(--brand);
  color: #fff;
  font-weight: 600;
}

.sub-cats {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  padding: 6px 0 2px 8px;
}

.sub-cats span {
  font-size: 12px;
  color: var(--muted);
  cursor: pointer;
  padding: 3px 7px;
  border-radius: 6px;
  background: #f4f2ec;
}

.sub-cats span.active,
.sub-cats span:hover {
  color: var(--brand-dark);
  background: var(--brand-soft);
  font-weight: 600;
}

.mt8 {
  margin-top: 8px;
}

.price-range {
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--muted);
}

.price-range :deep(.el-input-number) {
  width: 100%;
}

.apply {
  width: 100%;
  margin-top: 8px;
}

.results {
  flex: 1;
  min-width: 0;
}

.chips {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(196px, 1fr));
  gap: 18px;
  min-height: 200px;
}

.pager {
  display: flex;
  justify-content: center;
  margin-top: 30px;
}

@media (max-width: 900px) {
  .layout {
    flex-direction: column;
  }
  .filters {
    width: 100%;
    position: static;
  }
}
</style>
