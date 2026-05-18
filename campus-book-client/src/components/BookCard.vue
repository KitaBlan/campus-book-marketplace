<template>
  <div class="book-card" @click="goToDetail">
    <div class="book-cover">
      <el-image :src="book.coverImage || ''" fit="cover" class="cover-img">
        <template #error>
          <div class="cover-placeholder">
            <svg viewBox="0 0 48 48" fill="none" width="48" height="48">
              <rect x="8" y="4" width="32" height="40" rx="3" fill="#e2e8f0" stroke="#cbd5e1" stroke-width="1.5"/>
              <rect x="13" y="10" width="22" height="4" rx="1" fill="#cbd5e1"/>
              <rect x="13" y="17" width="16" height="3" rx="1" fill="#cbd5e1"/>
              <path d="M15 24h18" stroke="#cbd5e1" stroke-width="1.5" stroke-linecap="round"/>
              <path d="M15 28h14" stroke="#cbd5e1" stroke-width="1.5" stroke-linecap="round"/>
              <path d="M15 32h10" stroke="#cbd5e1" stroke-width="1.5" stroke-linecap="round"/>
            </svg>
          </div>
        </template>
      </el-image>
      <span class="condition-tag" :class="conditionClass">{{ conditionLabel }}</span>
      <button v-if="showFavorite" class="favorite-btn" @click.stop="toggleFavorite">
        <el-icon :size="18" :color="isFavorited ? '#ef4444' : '#94a3b8'">
          <StarFilled v-if="isFavorited" />
          <Star v-else />
        </el-icon>
      </button>
      <div class="discount-badge" v-if="book.originalPrice && book.price < book.originalPrice">
        -{{ Math.round((1 - book.price / book.originalPrice) * 100) }}%
      </div>
    </div>
    <div class="book-info">
      <h3 class="book-title" :title="book.title">{{ book.title }}</h3>
      <p class="book-author" v-if="book.author">{{ book.author }}</p>
      <div class="book-price-row">
        <span class="selling-price">
          <span class="price-symbol">&yen;</span>{{ book.price }}
        </span>
        <span class="original-price" v-if="book.originalPrice && book.originalPrice > book.price">
          &yen;{{ book.originalPrice }}
        </span>
      </div>
      <div class="book-meta">
        <span class="seller-name" v-if="book.sellerName">
          <el-icon :size="14"><User /></el-icon>
          {{ book.sellerName }}
        </span>
        <span class="view-count">
          <el-icon :size="14"><View /></el-icon>
          {{ book.viewCount || 0 }}
        </span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { StarFilled, Star, User, View } from '@element-plus/icons-vue'

const props = defineProps({
  book: { type: Object, required: true },
  showFavorite: { type: Boolean, default: true },
  isFavorited: { type: Boolean, default: false }
})

const emit = defineEmits(['favorite-toggle'])
const router = useRouter()

const conditionLabel = computed(() => {
  const map = { 1: '全新', 2: '几乎全新', 3: '良好', 4: '一般', 5: '较差' }
  return map[props.book.conditionLevel] || '良好'
})

const conditionClass = computed(() => {
  const map = { 1: 'tag-new', 2: 'tag-like-new', 3: 'tag-good', 4: 'tag-fair', 5: 'tag-poor' }
  return map[props.book.conditionLevel] || 'tag-good'
})

function goToDetail() { router.push(`/book/${props.book.id}`) }
function toggleFavorite() { emit('favorite-toggle', props.book.id) }
</script>

<style scoped lang="scss">
.book-card {
  background: #fff;
  border-radius: var(--radius-lg);
  overflow: hidden;
  cursor: pointer;
  transition: all 0.35s cubic-bezier(0.4, 0, 0.2, 1);
  border: 1px solid var(--border-color);

  &:hover {
    transform: translateY(-6px);
    box-shadow: 0 16px 32px rgba(0, 0, 0, 0.1);
    border-color: transparent;

    .cover-img { transform: scale(1.08); }
    .book-title { color: var(--primary); }
  }
}

.book-cover {
  position: relative;
  width: 100%;
  padding-top: 100%;
  overflow: hidden;
  background: #f8fafc;
}

.cover-img {
  position: absolute;
  top: 0; left: 0;
  width: 100%; height: 100%;
  transition: transform 0.5s cubic-bezier(0.4, 0, 0.2, 1);
}

.cover-placeholder {
  position: absolute;
  top: 0; left: 0;
  width: 100%; height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #f1f5f9, #f8fafc);
}

.condition-tag {
  position: absolute;
  top: 10px;
  left: 10px;
  padding: 3px 10px;
  border-radius: 20px;
  font-size: 11px;
  color: #fff;
  font-weight: 600;
  backdrop-filter: blur(4px);
  -webkit-backdrop-filter: blur(4px);
}

.tag-new { background: #10b981; }
.tag-like-new { background: #6366f1; }
.tag-good { background: #f59e0b; }
.tag-fair { background: #f97316; }
.tag-poor { background: #94a3b8; }

.discount-badge {
  position: absolute;
  bottom: 10px;
  right: 10px;
  padding: 3px 8px;
  border-radius: 20px;
  font-size: 11px;
  font-weight: 700;
  color: #fff;
  background: linear-gradient(135deg, #ef4444, #f97316);
}

.favorite-btn {
  position: absolute;
  top: 10px;
  right: 10px;
  width: 34px;
  height: 34px;
  border: none;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(8px);
  -webkit-backdrop-filter: blur(8px);
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: all 0.25s;

  &:hover {
    background: #fff;
    box-shadow: 0 4px 12px rgba(0, 0, 0, 0.12);
    transform: scale(1.1);
  }
}

.book-info {
  padding: 14px;
}

.book-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--text-primary);
  line-height: 1.4;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  margin-bottom: 4px;
  transition: color 0.25s;
}

.book-author {
  font-size: 12px;
  color: var(--text-secondary);
  margin-bottom: 8px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.book-price-row {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-bottom: 10px;
}

.selling-price {
  font-size: 20px;
  font-weight: 800;
  color: #ef4444;

  .price-symbol { font-size: 14px; font-weight: 600; }
}

.original-price {
  font-size: 12px;
  color: var(--text-placeholder);
  text-decoration: line-through;
}

.book-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: var(--text-secondary);

  .seller-name, .view-count {
    display: flex;
    align-items: center;
    gap: 3px;
  }
}
</style>
