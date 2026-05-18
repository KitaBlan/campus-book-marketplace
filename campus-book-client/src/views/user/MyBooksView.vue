<template>
  <div class="my-books page-container">
    <div class="page-header">
      <h2 class="page-title">我的发布</h2>
      <el-button type="primary" @click="$router.push('/book/publish')" :icon="Plus">发布新书</el-button>
    </div>

    <div v-loading="loading" class="books-list">
      <div v-if="books.length === 0" class="empty-state">
        <el-empty description="还没有发布过书籍">
          <el-button type="primary" @click="$router.push('/book/publish')">去发布</el-button>
        </el-empty>
      </div>

      <el-card v-for="book in books" :key="book.id" class="book-item" shadow="hover">
        <div class="book-content">
          <div class="book-cover">
            <el-image
              :src="book.coverImage || ''"
              fit="cover"
              style="width: 80px; height: 100px; border-radius: 6px;"
            >
              <template #error>
                <div class="cover-placeholder">
                  <el-icon :size="28"><Reading /></el-icon>
                </div>
              </template>
            </el-image>
          </div>
          <div class="book-info">
            <h3 class="book-title">{{ book.title }}</h3>
            <p class="book-author">{{ book.author }}</p>
            <p class="book-price">&yen;{{ book.price }}</p>
          </div>
          <div class="book-status">
            <el-tag :type="statusTagType(book.status)" size="large">
              {{ statusLabel(book.status) }}
            </el-tag>
          </div>
          <div class="book-actions">
            <el-button text type="primary" @click="editBook(book)">编辑</el-button>
            <el-button
              v-if="book.status === 'approved'"
              text
              @click="toggleStatus(book, 'off_shelf')"
            >
              下架
            </el-button>
            <el-button
              v-if="book.status === 'off_shelf'"
              text
              type="primary"
              @click="toggleStatus(book, 'approved')"
            >
              上架
            </el-button>
            <el-button text type="danger" @click="deleteBookItem(book)">删除</el-button>
          </div>
        </div>
      </el-card>
    </div>

    <div class="pagination-wrapper" v-if="myBookTotal > myBookPageSize">
      <el-pagination
        v-model:current-page="myBookPage"
        :page-size="myBookPageSize"
        :total="myBookTotal"
        layout="total, prev, pager, next"
        @current-change="fetchBooks"
      />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Reading } from '@element-plus/icons-vue'
import { getMyBooks, deleteBook, updateBookStatus } from '@/api/book'

const router = useRouter()
const books = ref([])
const loading = ref(false)

onMounted(() => {
  fetchBooks()
})

function statusTagType(status) {
  const map = {
    pending: 'warning',
    approved: 'success',
    rejected: 'danger',
    off_shelf: 'info',
    sold: 'primary'
  }
  return map[status] || 'info'
}

function statusLabel(status) {
  const map = {
    pending: '审核中',
    approved: '已上架',
    rejected: '已驳回',
    off_shelf: '已下架',
    sold: '已售出'
  }
  return map[status] || status || '未知'
}

const myBookPage = ref(1)
const myBookTotal = ref(0)
const myBookPageSize = ref(10)

async function fetchBooks() {
  loading.value = true
  try {
    const res = await getMyBooks({ page: myBookPage.value, pageSize: myBookPageSize.value })
    const data = res.data
    books.value = data.records || []
    myBookTotal.value = data.total || 0
  } catch {
    books.value = []
  } finally {
    loading.value = false
  }
}

function editBook(book) {
  router.push({ path: '/book/publish', query: { edit: book.id } })
}

async function toggleStatus(book, newStatus) {
  try {
    await updateBookStatus(book.id, newStatus)
    ElMessage.success(newStatus === 'off_shelf' ? '已下架' : '已上架')
    fetchBooks()
  } catch {
    ElMessage.error('操作失败')
  }
}

async function deleteBookItem(book) {
  try {
    await ElMessageBox.confirm(`确定要删除《${book.title}》吗？此操作不可恢复。`, '确认删除', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await deleteBook(book.id)
    ElMessage.success('删除成功')
    fetchBooks()
  } catch {
    // cancelled
  }
}
</script>

<style scoped lang="scss">
.my-books {
  max-width: 860px;
  margin: 0 auto;
  padding-top: 16px;
}

.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 20px;
}

.page-title {
  font-size: 22px;
  font-weight: 600;
  margin: 0;
}

.empty-state {
  padding: 60px 0;
}

.book-item {
  margin-bottom: 12px;
  border-radius: 8px;
}

.book-content {
  display: flex;
  align-items: center;
  gap: 16px;
}

.book-cover {
  flex-shrink: 0;
}

.cover-placeholder {
  width: 80px;
  height: 100px;
  border-radius: 6px;
  background: #f5f5f5;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--text-placeholder);
}

.book-info {
  flex: 1;
  min-width: 0;
}

.book-title {
  font-size: 16px;
  font-weight: 500;
  margin-bottom: 4px;
}

.book-author {
  font-size: 13px;
  color: var(--text-secondary);
  margin-bottom: 4px;
}

.book-price {
  font-size: 16px;
  font-weight: 600;
  color: #f56c6c;
}

.book-status {
  flex-shrink: 0;
}

.book-actions {
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.pagination-wrapper { display: flex; justify-content: center; margin-top: 24px; }
</style>
