<template>
  <div class="admin-logs page-container">
    <h2 class="page-title">操作日志</h2>

    <div class="toolbar">
      <el-select v-model="actionFilter" placeholder="操作类型" clearable style="width: 180px" @change="handleSearch">
        <el-option label="全部" value="" />
        <el-option label="用户启用" value="enable_user" />
        <el-option label="用户禁用" value="disable_user" />
        <el-option label="审核通过" value="approve_book" />
        <el-option label="审核驳回" value="reject_book" />
        <el-option label="创建分类" value="create_category" />
        <el-option label="修改分类" value="update_category" />
        <el-option label="删除分类" value="delete_category" />
        <el-option label="发布公告" value="create_announcement" />
        <el-option label="修改公告" value="update_announcement" />
        <el-option label="删除公告" value="delete_announcement" />
        <el-option label="删除书籍" value="delete_book" />
        <el-option label="删除评价" value="delete_review" />
      </el-select>
      <el-button type="primary" @click="handleSearch">搜索</el-button>
    </div>

    <el-table :data="logs" v-loading="loading" stripe border>
      <template #empty>
        <el-empty description="暂无操作日志" />
      </template>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column label="操作人" width="100">
        <template #default="{ row }">
          {{ row.operatorId }}
        </template>
      </el-table-column>
      <el-table-column label="操作类型" width="130">
        <template #default="{ row }">
          <el-tag :type="actionTag(row.action)" size="small">{{ actionLabel(row.action) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="对象类型" width="100">
        <template #default="{ row }">
          {{ targetTypeLabel(row.targetType) }}
        </template>
      </el-table-column>
      <el-table-column prop="targetId" label="对象ID" width="80" />
      <el-table-column prop="detail" label="详情" min-width="250" show-overflow-tooltip />
      <el-table-column prop="ip" label="IP" width="130" />
      <el-table-column label="操作时间" width="170">
        <template #default="{ row }">
          {{ formatDate(row.createTime) }}
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination-wrapper" v-if="total > 0">
      <el-pagination
        v-model:current-page="page"
        :page-size="pageSize"
        :total="total"
        layout="total, prev, pager, next, jumper"
        @current-change="fetchLogs"
      />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getAuditLogs } from '@/api/audit'

const logs = ref([])
const loading = ref(false)
const total = ref(0)
const page = ref(1)
const pageSize = ref(20)
const actionFilter = ref('')

onMounted(() => {
  fetchLogs()
})

function actionTag(action) {
  const map = {
    enable_user: 'success',
    disable_user: 'danger',
    approve_book: 'success',
    reject_book: 'danger',
    create_category: 'primary',
    update_category: 'warning',
    delete_category: 'danger',
    create_announcement: 'primary',
    update_announcement: 'warning',
    delete_announcement: 'danger',
    delete_book: 'danger',
    delete_review: 'danger'
  }
  return map[action] || 'info'
}

function actionLabel(action) {
  const map = {
    enable_user: '用户启用',
    disable_user: '用户禁用',
    approve_book: '审核通过',
    reject_book: '审核驳回',
    create_category: '创建分类',
    update_category: '修改分类',
    delete_category: '删除分类',
    create_announcement: '发布公告',
    update_announcement: '修改公告',
    delete_announcement: '删除公告',
    delete_book: '删除书籍',
    delete_review: '删除评价'
  }
  return map[action] || action || '未知'
}

function targetTypeLabel(type) {
  const map = {
    user: '用户',
    book: '书籍',
    category: '分类',
    announcement: '公告',
    review: '评价'
  }
  return map[type] || type || '未知'
}

async function fetchLogs() {
  loading.value = true
  try {
    const params = { page: page.value, pageSize: pageSize.value }
    if (actionFilter.value) params.action = actionFilter.value
    const res = await getAuditLogs(params)
    const data = res.data
    if (data.records) {
      logs.value = data.records
      total.value = data.total || 0
    } else {
      logs.value = []
      total.value = 0
    }
  } catch {
    logs.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  page.value = 1
  fetchLogs()
}

function formatDate(dateStr) {
  if (!dateStr) return ''
  return new Date(dateStr).toLocaleString('zh-CN')
}
</script>

<style scoped lang="scss">
.admin-logs {
  max-width: 1200px;
  margin: 0 auto;
  padding-top: 16px;
}

.page-title {
  font-size: 22px;
  font-weight: 600;
  margin-bottom: 16px;
}

.toolbar {
  display: flex;
  gap: 12px;
  margin-bottom: 16px;
}

.pagination-wrapper {
  display: flex;
  justify-content: center;
  margin-top: 20px;
}
</style>
