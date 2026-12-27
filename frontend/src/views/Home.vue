<template>
  <div class="home">
    <section class="hero">
      <div class="hero-inner">
        <div class="hero-copy">
          <p class="eyebrow">{{ t('home.eyebrow') }}</p>
          <h1 class="serif">{{ t('home.heroTitle1') }}<br />{{ t('home.heroTitle2') }}</h1>
          <p class="lead">{{ t('home.lead') }}</p>
          <div class="hero-search">
            <el-input v-model="keyword" size="large" :placeholder="t('home.searchPlaceholder')" clearable @keyup.enter="search">
              <template #prefix><el-icon :size="20"><Search /></el-icon></template>
            </el-input>
            <el-button type="warning" size="large" @click="search">{{ t('home.findBook') }}</el-button>
          </div>
          <div class="hot-words">
            <span>{{ t('home.hotSearch') }}</span>
            <a v-for="w in hotWords" :key="w" @click="searchWord(w)">{{ w }}</a>
          </div>
          <div class="hero-stats">
            <div><strong>{{ stats.bookCount ?? 0 }}</strong><span>{{ t('home.booksOnSale') }}</span></div>
            <div><strong>{{ stats.userCount ?? 0 }}</strong><span>{{ t('home.registeredUsers') }}</span></div>
            <div><strong>{{ stats.completedCount ?? 0 }}</strong><span>{{ t('home.completedDeals') }}</span></div>
          </div>
        </div>
        <div class="hero-visual">
          <div class="book-stack">
            <img v-for="(b, i) in heroBooks" :key="b.id" :src="b.coverImage" :class="'stack-' + i" :alt="b.title" />
          </div>
          <div class="float-card">
            <el-icon><CircleCheckFilled /></el-icon>
            <div>
              <strong>{{ t('home.verifiedListing') }}</strong>
              <span>{{ t('home.dealCount', { count: stats.orderCount ?? 0 }) }}</span>
            </div>
          </div>
        </div>
      </div>
    </section>

    <div class="page">
      <div v-if="scrollNotice" class="marquee">
        <el-icon><BellFilled /></el-icon>
        <span class="label">{{ t('home.notice') }}</span>
        <span class="text">{{ scrollNotice }}</span>
        <router-link to="/notifications" class="more">{{ t('home.more') }}</router-link>
      </div>

      <div class="section-head">
        <div>
          <h2>{{ t('home.categoryTitle') }}</h2>
          <div class="sub">{{ t('home.categorySub') }}</div>
        </div>
        <router-link class="link" to="/books">{{ t('home.allBooks') }} <el-icon><ArrowRight /></el-icon></router-link>
      </div>
      <div class="cat-grid">
        <div v-for="cat in categories" :key="cat.id" class="cat-card" @click="goCategory(cat.id)">
          <div class="cat-icon"><el-icon :size="26"><component :is="iconOf(cat.icon)" /></el-icon></div>
          <div class="cat-body">
            <strong>{{ cat.name }}</strong>
            <span>{{ cat.children?.map((c) => c.name).slice(0, 3).join(' · ') }}</span>
          </div>
          <el-icon class="arrow"><ArrowRight /></el-icon>
        </div>
      </div>

      <div class="section-head">
        <div>
          <h2>{{ t('home.hotTitle') }}</h2>
          <div class="sub">{{ t('home.hotSub') }}</div>
        </div>
        <router-link class="link" to="/books?sort=popular">{{ t('home.moreHot') }} <el-icon><ArrowRight /></el-icon></router-link>
      </div>
      <div class="book-grid hot-grid">
        <BookCard v-for="book in hotBooks" :key="book.id" :book="book" />
      </div>

      <div class="notice-band" v-if="normalNotices.length">
        <div class="notice-head">
          <h3><el-icon><Document /></el-icon> {{ t('home.campusNotice') }}</h3>
          <router-link to="/notifications">{{ t('home.viewAll') }}</router-link>
        </div>
        <ul>
          <li v-for="n in normalNotices" :key="n.id">
            <span class="dot"></span>
            <div>
              <strong>{{ n.title }}</strong>
              <p class="line-1">{{ n.content }}</p>
            </div>
            <time>{{ formatDate(n.publishTime) }}</time>
          </li>
        </ul>
      </div>

      <div class="section-head">
        <div>
          <h2>{{ t('home.latestTitle') }}</h2>
          <div class="sub">{{ t('home.latestSub') }}</div>
        </div>
        <router-link class="link" to="/books">{{ t('home.viewAll') }} <el-icon><ArrowRight /></el-icon></router-link>
      </div>
      <div class="book-grid" v-loading="loading">
        <BookCard v-for="book in latestBooks" :key="book.id" :book="book" />
      </div>
      <el-empty v-if="!loading && !latestBooks.length" :description="t('home.emptyBooks')" />

      <div class="major-band">
        <div class="major-copy">
          <h3 class="serif">{{ t('home.majorTitle') }}</h3>
          <p>{{ t('home.majorSub') }}</p>
        </div>
        <div class="major-chips">
          <a v-for="m in majors" :key="m" @click="searchMajor(m)">{{ m }}</a>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import api from '@/api'
import BookCard from '@/components/BookCard.vue'

const router = useRouter()
const { t, tm } = useI18n()
const keyword = ref('')
const hotWords = computed(() => tm('home.hotWords'))
const majors = computed(() => tm('home.majors'))
const categories = ref([])
const hotBooks = ref([])
const latestBooks = ref([])
const normalNotices = ref([])
const scrollNotice = ref('')
const stats = ref({})
const loading = ref(false)
const heroBooks = ref([])

function iconOf(name) {
  const map = {
    Reading: 'Reading', Medal: 'Medal', Notebook: 'Notebook', Collection: 'Collection'
  }
  return map[name] || 'Reading'
}

function search() {
  router.push({ path: '/books', query: keyword.value ? { keyword: keyword.value } : {} })
}

function searchWord(w) {
  keyword.value = w
  search()
}

function searchMajor(m) {
  router.push({ path: '/books', query: { major: m } })
}

function goCategory(id) {
  router.push({ path: '/books', query: { categoryId: id } })
}

function formatDate(v) {
  return v ? String(v).slice(5, 16) : ''
}

onMounted(async () => {
  loading.value = true
  try {
    const [cats, hot, latest, scrolls, notices, stat] = await Promise.all([
      api.categories(),
      api.hotBooks(4),
      api.books({ page: 1, size: 8, sort: 'latest' }),
      api.announcements('scroll'),
      api.announcements('normal'),
      api.publicStats()
    ])
    categories.value = cats
    hotBooks.value = hot
    latestBooks.value = latest.records
    scrollNotice.value = scrolls?.[0]?.content || ''
    normalNotices.value = notices?.slice(0, 3) || []
    stats.value = stat || {}
    heroBooks.value = hot.slice(0, 3)
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.hero {
  background: radial-gradient(1200px 500px at 80% -10%, rgba(217, 154, 43, 0.28), transparent 60%),
    linear-gradient(135deg, #1d3d36 0%, #2f6b5e 55%, #3f8a78 100%);
  color: #fff;
  padding: 56px 20px 64px;
  position: relative;
  overflow: hidden;
}

.hero::after {
  content: '';
  position: absolute;
  right: -120px;
  bottom: -160px;
  width: 420px;
  height: 420px;
  border-radius: 50%;
  border: 1px solid rgba(255, 255, 255, 0.18);
}

.hero-inner {
  max-width: 1200px;
  margin: 0 auto;
  display: flex;
  gap: 40px;
  align-items: center;
  flex-wrap: wrap;
}

.hero-copy {
  flex: 1 1 520px;
  min-width: 300px;
}

.eyebrow {
  font-size: 13px;
  letter-spacing: 3px;
  color: #e8c37a;
  margin: 0 0 14px;
}

.hero h1 {
  font-size: 46px;
  line-height: 1.3;
  margin: 0 0 16px;
  letter-spacing: 2px;
}

.lead {
  color: #d6e5e0;
  font-size: 15px;
  line-height: 1.9;
  max-width: 520px;
}

.hero-search {
  display: flex;
  gap: 10px;
  margin-top: 26px;
  max-width: 560px;
}

.hero-search :deep(.el-input__wrapper) {
  border-radius: 999px;
  padding-left: 18px;
  height: 50px;
  box-shadow: 0 10px 30px rgba(0, 0, 0, 0.12);
}

.hero-search :deep(.el-button) {
  border-radius: 999px;
  height: 50px;
  padding: 0 26px;
  background: linear-gradient(135deg, #e0a33e, #f0c368);
  border: none;
  color: #3d2b0a;
  font-weight: 700;
}

.hot-words {
  margin-top: 14px;
  font-size: 12px;
  color: #b9d0c9;
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.hot-words a {
  color: #e7f0ed;
  cursor: pointer;
  border-bottom: 1px dashed rgba(255, 255, 255, 0.35);
}

.hero-stats {
  display: flex;
  gap: 42px;
  margin-top: 34px;
}

.hero-stats div {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.hero-stats strong {
  font-size: 28px;
  letter-spacing: 1px;
}

.hero-stats span {
  font-size: 12px;
  color: #b9d0c9;
}

.hero-visual {
  flex: 0 1 380px;
  position: relative;
  height: 330px;
  display: none;
}

.book-stack {
  position: relative;
  width: 100%;
  height: 100%;
}

.book-stack img {
  position: absolute;
  width: 180px;
  height: 250px;
  object-fit: cover;
  border-radius: 8px;
  box-shadow: 0 18px 40px rgba(0, 0, 0, 0.35);
  border: 4px solid rgba(255, 255, 255, 0.12);
}

.stack-0 {
  left: 20px;
  top: 40px;
  transform: rotate(-8deg);
}

.stack-1 {
  left: 110px;
  top: 16px;
  z-index: 2;
  transform: rotate(2deg);
}

.stack-2 {
  left: 205px;
  top: 50px;
  transform: rotate(9deg);
}

.float-card {
  position: absolute;
  left: 0;
  bottom: -6px;
  background: rgba(255, 255, 255, 0.95);
  color: #1e2a32;
  border-radius: 14px;
  padding: 10px 16px;
  display: flex;
  gap: 10px;
  align-items: center;
  box-shadow: 0 12px 30px rgba(0, 0, 0, 0.2);
  z-index: 3;
}

.float-card .el-icon {
  color: #4f8a5b;
  font-size: 24px;
}

.float-card strong {
  display: block;
  font-size: 13px;
}

.float-card span {
  font-size: 11px;
  color: #6d7b85;
}

.marquee {
  margin-top: -26px;
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 999px;
  padding: 10px 18px;
  display: flex;
  align-items: center;
  gap: 10px;
  box-shadow: var(--shadow-sm);
  font-size: 13px;
  color: #48565f;
  position: relative;
  z-index: 2;
}

.marquee .el-icon {
  color: var(--accent);
}

.marquee .label {
  font-weight: 700;
  color: var(--brand);
  flex-shrink: 0;
}

.marquee .text {
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  flex: 1;
}

.marquee .more {
  color: var(--brand);
  flex-shrink: 0;
  font-size: 12px;
}

.cat-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
  gap: 14px;
}

.cat-card {
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 14px;
  padding: 18px;
  display: flex;
  gap: 14px;
  align-items: center;
  cursor: pointer;
  transition: all 0.2s;
}

.cat-card:hover {
  border-color: var(--brand);
  box-shadow: var(--shadow-sm);
  transform: translateY(-2px);
}

.cat-icon {
  width: 48px;
  height: 48px;
  border-radius: 12px;
  background: var(--brand-soft);
  color: var(--brand);
  display: grid;
  place-items: center;
  flex-shrink: 0;
}

.cat-body {
  display: flex;
  flex-direction: column;
  gap: 4px;
  flex: 1;
  min-width: 0;
}

.cat-body span {
  font-size: 12px;
  color: var(--muted);
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.cat-card .arrow {
  color: #b9b2a4;
}

.link {
  font-size: 13px;
  color: var(--brand);
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.book-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(200px, 1fr));
  gap: 18px;
}

.hot-grid {
  grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
}

.notice-band {
  margin-top: 40px;
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 18px;
  padding: 20px 24px;
}

.notice-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}

.notice-head h3 {
  font-size: 16px;
  display: flex;
  align-items: center;
  gap: 8px;
}

.notice-head a {
  font-size: 12px;
  color: var(--brand);
}

.notice-band ul {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.notice-band li {
  display: flex;
  gap: 12px;
  align-items: flex-start;
}

.dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--accent);
  margin-top: 7px;
  flex-shrink: 0;
}

.notice-band li div {
  flex: 1;
  min-width: 0;
}

.notice-band li strong {
  font-size: 14px;
}

.notice-band li p {
  margin: 3px 0 0;
  font-size: 12px;
  color: var(--muted);
}

.notice-band time {
  font-size: 12px;
  color: #9aa7ae;
  flex-shrink: 0;
}

.major-band {
  margin-top: 48px;
  background: linear-gradient(120deg, #f3efe4, #eaf2ef);
  border: 1px solid #e3ddcf;
  border-radius: 20px;
  padding: 30px 32px;
  display: flex;
  gap: 24px;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
}

.major-copy h3 {
  font-size: 22px;
  margin-bottom: 8px;
}

.major-copy p {
  margin: 0;
  color: var(--muted);
  font-size: 13px;
}

.major-chips {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.major-chips a {
  background: #fff;
  border: 1px solid #ddd6c6;
  padding: 8px 16px;
  border-radius: 999px;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s;
}

.major-chips a:hover {
  background: var(--brand);
  color: #fff;
  border-color: var(--brand);
}

@media (min-width: 1000px) {
  .hero-visual {
    display: block;
  }
}

@media (max-width: 640px) {
  .hero h1 {
    font-size: 32px;
  }
  .hero-search {
    flex-direction: column;
  }
  .hero-search :deep(.el-button) {
    height: 44px;
  }
  .hero-stats {
    gap: 24px;
  }
}
</style>
