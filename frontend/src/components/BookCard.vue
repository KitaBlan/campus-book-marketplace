<template>
  <article class="book-card" @click="open">
    <div class="cover">
      <img v-if="cover" :src="cover" :alt="book.title" loading="lazy" @error="broken = true" v-show="!broken" />
      <div v-if="!cover || broken" class="cover-fallback">
        <span class="fb-title">{{ book.title }}</span>
        <span class="fb-author">{{ book.author }}</span>
      </div>
      <span class="condition">{{ t('common.conditionNew', { level: book.conditionLevel }) }}</span>
      <span v-if="book.status === 'sold'" class="sold-mask">{{ t('common.sold') }}</span>
    </div>
    <div class="body">
      <h3 class="line-2">{{ book.title }}</h3>
      <p class="author line-1">{{ book.author || t('common.unknownAuthor') }} · {{ book.publisher || t('common.publisherUnknown') }}</p>
      <div class="tags">
        <span v-if="book.course" class="mini-tag">{{ book.course }}</span>
        <span v-if="book.major" class="mini-tag ghost">{{ book.major }}</span>
      </div>
      <div class="foot">
        <span class="price"><small>¥</small>{{ formatPrice(book.price) }}</span>
        <span class="seller line-1">
          <el-icon><User /></el-icon>{{ book.sellerNickname || t('common.classmate') }}
          <em v-if="book.sellerCreditScore">{{ t('common.creditScore', { score: book.sellerCreditScore }) }}</em>
        </span>
      </div>
    </div>
  </article>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'

const props = defineProps({ book: { type: Object, required: true } })
const router = useRouter()
const { t } = useI18n()
const broken = ref(false)

const cover = computed(() => props.book.coverImage || props.book.images?.[0] || '')

function formatPrice(v) {
  return Number(v || 0).toFixed(2)
}

function open() {
  router.push(`/book/${props.book.id}`)
}
</script>

<style scoped>
.book-card {
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 16px;
  overflow: hidden;
  cursor: pointer;
  transition: transform 0.25s ease, box-shadow 0.25s ease;
  display: flex;
  flex-direction: column;
}

.book-card:hover {
  transform: translateY(-5px);
  box-shadow: var(--shadow-md);
}

.cover {
  position: relative;
  aspect-ratio: 3 / 4;
  background: #eae5da;
  overflow: hidden;
}

.cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.4s ease;
}

.book-card:hover .cover img {
  transform: scale(1.04);
}

.cover-fallback {
  width: 100%;
  height: 100%;
  background: linear-gradient(160deg, #2f6b5e, #6b9a8c);
  color: #fff;
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 18px;
  gap: 8px;
}

.fb-title {
  font-size: 18px;
  font-weight: 700;
  line-height: 1.5;
  font-family: 'Noto Serif SC', serif;
}

.fb-author {
  font-size: 12px;
  opacity: 0.8;
}

.condition {
  position: absolute;
  top: 10px;
  left: 10px;
  background: rgba(255, 255, 255, 0.92);
  color: var(--brand-dark);
  font-size: 12px;
  font-weight: 700;
  padding: 3px 9px;
  border-radius: 999px;
}

.sold-mask {
  position: absolute;
  inset: 0;
  background: rgba(30, 42, 50, 0.55);
  color: #fff;
  display: grid;
  place-items: center;
  font-size: 18px;
  letter-spacing: 6px;
}

.body {
  padding: 14px 14px 16px;
  display: flex;
  flex-direction: column;
  gap: 6px;
  flex: 1;
}

.body h3 {
  font-size: 15px;
  line-height: 1.45;
  min-height: 43px;
  font-weight: 700;
}

.author {
  font-size: 12px;
  color: var(--muted);
  margin: 0;
}

.tags {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
  min-height: 20px;
}

.mini-tag {
  font-size: 11px;
  padding: 1px 7px;
  border-radius: 4px;
  background: var(--accent-soft);
  color: #8a5a12;
}

.mini-tag.ghost {
  background: #f1efe8;
  color: #6f7b74;
}

.foot {
  margin-top: auto;
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
}

.price {
  font-size: 20px;
}

.seller {
  font-size: 11px;
  color: var(--muted);
  display: inline-flex;
  align-items: center;
  gap: 3px;
  max-width: 120px;
}

.seller em {
  font-style: normal;
  color: #a2833c;
}
</style>
