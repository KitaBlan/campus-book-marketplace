<template>
  <div class="admin-feedback page-container">
    <h2 class="page-title">反馈管理</h2>

    <div class="toolbar">
      <el-select v-model="typeFilter" placeholder="反馈类型" clearable style="width: 140px" @change="handleSearch">
        <el-option label="全部" value="" />
        <el-option label="Bug反馈" value="bug" />
        <el-option label="功能建议" value="feature" />
        <el-option label="举报" value="report" />
      </el-select>
      <el-select v-model="statusFilter" placeholder="处理状态" clearable style="width: 140px" @change="handleSearch">
        <el-option label="全部" value="" />
        <el-option label="待处理" value="pending" />
        <el-option label="已解决" value="resolved" />
      </el-select>
      <el-button type="primary" @click="handleSearch">搜索</el-button>
    </div>

    <el-table :data="feedbacks" v-loading="loading" stripe border>
      <template #empty><el-empty description="暂无反馈" /></template>
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column prop="userId" label="用户ID" width="80" />
      <el-table-column label="类型" width="100">
        <template #default="{ row }">
          <el-tag :type="typeTag(row.type)" size="small">{{ typeLabel(row.type) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="content" label="内容" min-width="200" show-overflow-tooltip />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 'resolved' ? 'success' : 'warning'" size="small">
            {{ row.status === 'resolved' ? '已解决' : '待处理' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="reply" label="回复" min-width="150" show-overflow-tooltip />
      <el-table-column prop="createTime" label="提交时间" width="170">
        <template #default="{ row }">{{ formatDate(row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="150" align="center">
        <template #default="{ row }">
          <el-button size="small" text type="primary" @click="openReply(row)">回复</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination-wrapper" v-if="total > 0">
      <el-pagination v-model:current-page="page" :page-size="pageSize" :total="total"
        layout="total, prev, pager, next, jumper" @current-change="fetchFeedbacks" />
    </div>

    <el-dialog v-model="replyDialog.visible" title="回复反馈" width="500px">
      <el-form>
        <el-form-item label="反馈内容"><p>{{ replyDialog.content }}</p></el-form-item>
        <el-form-item label="回复">
          <el-input v-model="replyDialog.reply" type="textarea" :rows="4" placeholder="请输入回复内容" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="replyDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="replyDialog.submitting" @click="submitReply">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getFeedbacks, replyFeedback } from '@/api/feedback'

const feedbacks = ref([])
const loading = ref(false)
const total = ref(0)
const page = ref(1)
const pageSize = ref(20)
const typeFilter = ref('')
const statusFilter = ref('')

const replyDialog = ref({
  visible: false, id: null, content: '', reply: '', submitting: false
})

onMounted(() => fetchFeedbacks())

function typeTag(type) {
  return { bug: 'danger', feature: 'primary', report: 'warning' }[type] || 'info'
}
function typeLabel(type) {
  return { bug: 'Bug反馈', feature: '功能建议', report: '举报' }[type] || type
}

async function fetchFeedbacks() {
  loading.value = true
  try {
    const params = { page: page.value, pageSize: pageSize.value }
    if (typeFilter.value) params.type = typeFilter.value
    if (statusFilter.value) params.status = statusFilter.value
    const res = await getFeedbacks(params)
    const data = res.data
    feedbacks.value = data.records || []
    total.value = data.total || 0
  } catch {
    feedbacks.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleSearch() { page.value = 1; fetchFeedbacks() }

function openReply(row) {
  replyDialog.value.id = row.id
  replyDialog.value.content = row.content
  replyDialog.value.reply = row.reply || ''
  replyDialog.value.visible = true
}

async function submitReply() {
  if (!replyDialog.value.reply.trim()) { ElMessage.warning('请输入回复内容'); return }
  replyDialog.value.submitting = true
  try {
    await replyFeedback(replyDialog.value.id, replyDialog.value.reply)
    ElMessage.success('回复成功')
    replyDialog.value.visible = false
    fetchFeedbacks()
  } catch {
    ElMessage.error('回复失败')
  } finally {
    replyDialog.value.submitting = false
  }
}

function formatDate(d) { return d ? new Date(d).toLocaleString('zh-CN') : '' }
</script>

<style scoped lang="scss">
.admin-feedback { max-width: 1100px; margin: 0 auto; padding-top: 16px; }
.page-title { font-size: 22px; font-weight: 600; margin-bottom: 16px; }
.toolbar { display: flex; gap: 12px; margin-bottom: 16px; }
.pagination-wrapper { display: flex; justify-content: center; margin-top: 20px; }
</style>
