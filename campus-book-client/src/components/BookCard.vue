<template>
  <div class="book-card" @click="goToDetail">
    <div class="book-cover">
      <el-image
        :src="book.coverImage || ''"
        fit="cover"
        class="cover-img"
      >
        <template #error>
          <div class="cover-placeholder">
            <el-icon :size="40"><Reading /></el-icon>
            <span class="placeholder-text">{{ book.title?.substring(0, 4) }}</span>
          </div>
        </template>
      </el-image>
      <div class="condition-tag" :class="conditionClass">{{ conditionLabel }}</div>
      <div class="favorite-btn" v-if="showFavorite" @click.stop="toggleFavorite">
        <el-icon :size="20" :color="isFavorited ? '#f56c6c' : '#c0c4cc'">
          <StarFilled v-if="isFavorited" />
          <Star v-else />
        </el-icon>
      </div>
    </div>
    <div class="book-info">
      <h3 class="book-title" :title="book.title">{{ book.title }}</h3>
      <p class="book-author" v-if="book.author">{{ book.author }}</p>
      <div class="book-price-row">
        <span class="selling-price">&yen;{{ book.price }}</span>
        <span class="original-price" v-if="book.originalPrice">&yen;{{ book.originalPrice }}</span>
      </div>
      <div class="book-meta">
        <span class="seller-name" v-if="book.sellerNickname || book.sellerName">
          <el-icon><User /></el-icon>
          {{ book.sellerNickname || book.sellerName }}
        </span>
        <span class="view-count">
          <el-icon><View /></el-icon>
          {{ book.viewCount || 0 }}
        </span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { Reading, StarFilled, Star, User, View } from '@element-plus/icons-vue'

const props = defineProps({
  book: {
    type: Object,
    required: true
  },
  showFavorite: {
    type: Boolean,
    default: true
  },
  isFavorited: {
    type: Boolean,
    default: false
  }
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

function goToDetail() {
  router.push(`/book/${props.book.id}`)
}

function toggleFavorite() {
  emit('favorite-toggle', props.book.id)
}
</script>

<style scoped lang="scss">
.book-card {
  background: #fff;
  border-radius: 8px;
  overflow: hidden;
  cursor: pointer;
  transition: all 0.3s ease;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06);

  &:hover {
    transform: translateY(-4px);
    box-shadow: 0 8px 24px rgba(0, 0, 0, 0.12);
  }
}

.book-cover {
  position: relative;
  width: 100%;
  padding-top: 100%;
  overflow: hidden;
  background: #f5f5f5;
}

.cover-img {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
}

.cover-placeholder {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #e8f4fd, #f0f0f0);
  color: var(--text-secondary);

  .placeholder-text {
    margin-top: 6px;
    font-size: 14px;
    color: var(--text-secondary);
  }
}

.condition-tag {
  position: absolute;
  top: 8px;
  left: 8px;
  padding: 2px 8px;
  border-radius: 4px;
  font-size: 12px;
  color: #fff;
  font-weight: 500;
}

.tag-new { background: #67c23a; }
.tag-like-new { background: #409eff; }
.tag-good { background: #e6a23c; }
.tag-fair { background: #f56c6c; }
.tag-poor { background: #909399; }

.favorite-btn {
  position: absolute;
  top: 8px;
  right: 8px;
  width: 32px;
  height: 32px;
  background: rgba(255, 255, 255, 0.9);
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all 0.2s;

  &:hover {
    background: #fff;
    box-shadow: 0 2px 8px rgba(0, 0, 0, 0.15);
  }
}

.book-info {
  padding: 12px;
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
}

.book-author {
  font-size: 13px;
  color: var(--text-secondary);
  margin-bottom: 6px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.book-price-row {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-bottom: 8px;
}

.selling-price {
  font-size: 18px;
  font-weight: 700;
  color: #f56c6c;
}

.original-price {
  font-size: 13px;
  color: var(--text-placeholder);
  text-decoration: line-through;
}

.book-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: var(--text-secondary);

  .seller-name,
  .view-count {
    display: flex;
    align-items: center;
    gap: 3px;
  }
}
</style>
