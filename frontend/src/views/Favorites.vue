<template>
  <div class="page">
    <h1 class="page-title serif">{{ t('favorites.title') }}</h1>
    <p class="page-sub">{{ t('favorites.sub') }}</p>
    <div v-loading="loading" class="grid">
      <BookCard v-for="book in books" :key="book.id" :book="book" />
    </div>
    <el-empty v-if="!loading && !books.length" :description="t('favorites.empty')">
      <el-button type="primary" plain @click="$router.push('/books')">{{ t('favorites.browse') }}</el-button>
    </el-empty>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import api from '@/api'
import BookCard from '@/components/BookCard.vue'

const { t } = useI18n()
const books = ref([])
const loading = ref(false)

onMounted(async () => {
  loading.value = true
  try {
    books.value = await api.favorites()
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(200px, 1fr));
  gap: 18px;
  min-height: 160px;
}
</style>
