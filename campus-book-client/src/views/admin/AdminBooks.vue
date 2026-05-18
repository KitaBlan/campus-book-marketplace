<template>
  <div class="admin-books page-container">
    <h2 class="page-title">书籍审核</h2>

    <el-tabs v-model="activeTab" @tab-change="handleTabChange">
      <el-tab-pane label="待审核" name="pending" />
      <el-tab-pane label="已审核" name="reviewed" />
    </el-tabs>

    <el-table
      :data="books"
      v-loading="loading"
      stripe
      style="width: 100%"
      border
    >
      <el-table-column label="封面" width="80" align="center">
        <template #default="{ row }">
          <el-image
            :src="row.coverImage || ''"
            fit="cover"
            style="width: 48px; height: 60px; border-radius: 4px;"
          >
            <template #error>
              <div class="cover-placeholder">
                <el-icon :size="18"><Reading /></el-icon>
              </div>
            </template>
          </el-image>
        </template>
      </el-table-column>
      <el-table-column prop="title" label="书名" min-width="160" show-overflow-tooltip />
      <el-table-column prop="author" label="作者" width="120" />
      <el-table-column label="卖家" width="120">
        <template #default="{ row }">
          {{ row.sellerNickname || row.seller?.nickname || '未知' }}
        </template>
      </el-table-column>
      <el-table-column prop="price" label="售价" width="100" align="center">
        <template #default="{ row }">
          <span style="color: #f56c6c; font-weight: 600;">&yen;{{ row.price }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="发布时间" width="170">
        <template #default="{ row }">
          {{ formatDate(row.createTime) }}
        </template>
      </el-table-column>
      <el-table-column label="操作" width="200" align="center" v-if="activeTab === 'pending'">
        <template #default="{ row }">
          <el-button size="small" type="success" @click="approveBook(row)">通过</el-button>
          <el-button size="small" type="danger" @click="showRejectDialog(row)">驳回</el-button>
        </template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="100" align="center" v-else>
        <template #default="{ row }">
          <el-tag :type="reviewedStatusTag(row.status)" size="small">
            {{ reviewedStatusLabel(row.status) }}
          </el-tag>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination-wrapper" v-if="total > 0">
      <el-pagination
        v-model:current-page="page"
        :page-size="pageSize"
        :total="total"
        layout="total, prev, pager, next, jumper"
        @current-change="fetchBooks"
      />
    </div>

    <!-- Reject Dialog -->
    <el-dialog v-model="rejectDialog.visible" title="驳回原因" width="420px">
      <el-input
        v-model="rejectDialog.reason"
        type="textarea"
        :rows="4"
        placeholder="请输入驳回原因"
      />
      <template #footer>
        <el-button @click="rejectDialog.visible = false">取消</el-button>
        <el-button type="danger" :loading="rejectDialog.submitting" @click="rejectBook">确认驳回</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Reading } from '@element-plus/icons-vue'
import { getPendingBooks, getReviewedBooks, auditBook } from '@/api/admin'

const books = ref([])
const loading = ref(false)
const total = ref(0)
const page = ref(1)
const pageSize = ref(15)
const activeTab = ref('pending')

const rejectDialog = ref({
  visible: false,
  bookId: null,
  reason: '',
  submitting: false
})

onMounted(() => {
  fetchBooks()
})

async function fetchBooks() {
  loading.value = true
  try {
    const params = {
      page: page.value,
      pageSize: pageSize.value
    }
    const api = activeTab.value === 'pending' ? getPendingBooks : getReviewedBooks
    const res = await api(params)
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

function handleTabChange() {
  page.value = 1
  fetchBooks()
}

async function approveBook(row) {
  try {
    await auditBook(row.id, { status: 'approved' })
    ElMessage.success('已审核通过')
    fetchBooks()
  } catch {
    ElMessage.error('操作失败')
  }
}

function showRejectDialog(row) {
  rejectDialog.value.bookId = row.id
  rejectDialog.value.reason = ''
  rejectDialog.value.visible = true
}

async function rejectBook() {
  if (!rejectDialog.value.reason.trim()) {
    ElMessage.warning('请输入驳回原因')
    return
  }
  rejectDialog.value.submitting = true
  try {
    await auditBook(rejectDialog.value.bookId, {
      status: 'rejected',
      reason: rejectDialog.value.reason
    })
    ElMessage.success('已驳回')
    rejectDialog.value.visible = false
    fetchBooks()
  } catch {
    ElMessage.error('操作失败')
  } finally {
    rejectDialog.value.submitting = false
  }
}

function reviewedStatusTag(status) {
  const map = { approved: 'success', rejected: 'danger', sold: 'primary', off_shelf: 'warning' }
  return map[status] || 'info'
}
function reviewedStatusLabel(status) {
  const map = { approved: '已通过', rejected: '已驳回', sold: '已售出', off_shelf: '已下架' }
  return map[status] || status
}

function formatDate(dateStr) {
  if (!dateStr) return ''
  return new Date(dateStr).toLocaleString('zh-CN')
}
</script>

<style scoped lang="scss">
.admin-books {
  max-width: 1100px;
  margin: 0 auto;
  padding-top: 16px;
}

.page-title {
  font-size: 22px;
  font-weight: 600;
  margin-bottom: 16px;
}

.cover-placeholder {
  width: 48px;
  height: 60px;
  border-radius: 4px;
  background: #f5f5f5;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--text-placeholder);
}

.pagination-wrapper {
  display: flex;
  justify-content: center;
  margin-top: 20px;
}
</style>
