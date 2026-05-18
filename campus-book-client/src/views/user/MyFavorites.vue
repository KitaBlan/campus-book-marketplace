<template>
  <div class="my-favorites page-container">
    <h2 class="page-title">我的收藏</h2>

    <div v-loading="loading" class="favorites-content">
      <div v-if="books.length === 0" class="empty-state">
        <el-empty description="还没有收藏任何书籍">
          <el-button type="primary" @click="$router.push('/')">去逛逛</el-button>
        </el-empty>
      </div>

      <div v-else>
        <el-row :gutter="[20, 20]">
          <el-col :xs="12" :sm="8" :md="6" v-for="book in books" :key="book.id">
            <BookCard
              :book="book"
              :is-favorited="true"
              @favorite-toggle="handleRemoveFavorite"
            />
          </el-col>
        </el-row>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import BookCard from '@/components/BookCard.vue'
import { getFavorites, removeFavorite } from '@/api/favorite'

const books = ref([])
const loading = ref(false)

onMounted(() => {
  fetchFavorites()
})

async function fetchFavorites() {
  loading.value = true
  try {
    const res = await getFavorites()
    const data = res.data
    if (data && data.records) {
      books.value = data.records
    } else if (Array.isArray(data)) {
      books.value = data
    } else {
      books.value = []
    }
  } catch {
    books.value = []
  } finally {
    loading.value = false
  }
}

async function handleRemoveFavorite(bookId) {
  try {
    await removeFavorite(bookId)
    books.value = books.value.filter(b => b.id !== bookId)
    ElMessage.success('已取消收藏')
  } catch {
    ElMessage.error('操作失败')
  }
}
</script>

<style scoped lang="scss">
.my-favorites {
  max-width: 1100px;
  margin: 0 auto;
  padding-top: 16px;
}

.page-title {
  font-size: 22px;
  font-weight: 600;
  margin-bottom: 20px;
}

.empty-state {
  padding: 60px 0;
}
</style>
