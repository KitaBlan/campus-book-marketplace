<template>
  <div class="admin-page">
    <div class="toolbar">
      <el-select v-model="status" :placeholder="t('admin.feedback.statusPlaceholder')" clearable style="width: 150px" @change="load(1)">
        <el-option :label="t('admin.feedback.pending')" value="pending" />
        <el-option :label="t('admin.feedback.processed')" value="processed" />
      </el-select>
      <el-button type="primary" @click="load(1)">{{ t('admin.reports.query') }}</el-button>
    </div>

    <div class="table-card">
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="userId" :label="t('admin.feedback.userId')" width="90" />
        <el-table-column prop="type" :label="t('admin.feedback.type')" width="110" />
        <el-table-column prop="content" :label="t('admin.feedback.content')" min-width="280" show-overflow-tooltip />
        <el-table-column prop="contact" :label="t('admin.feedback.contact')" width="140" />
        <el-table-column :label="t('common.status')" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 'processed' ? 'success' : 'warning'">
              {{ row.status === 'processed' ? t('admin.feedback.processed') : t('admin.feedback.pending') }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" :label="t('admin.reports.submittedAt')" width="160">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column :label="t('common.actions')" width="100">
          <template #default="{ row }">
            <el-button size="small" text type="primary" @click="openReply(row)">{{ t('admin.feedback.reply') }}</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination background layout="total, prev, pager, next" :total="total" :page-size="size"
          :current-page="page" @current-change="load" />
      </div>
    </div>

    <el-dialog v-model="visible" :title="t('admin.feedback.replyTitle')" width="480px">
      <p class="fb-content">{{ current?.content }}</p>
      <el-input v-model="reply" type="textarea" :rows="4" maxlength="500" show-word-limit :placeholder="t('admin.feedback.replyPlaceholder')" />
      <template #footer>
        <el-button @click="visible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" @click="submit">{{ t('admin.feedback.submitReply') }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import api from '@/api'

const { t } = useI18n()
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = 10
const status = ref('')
const loading = ref(false)
const visible = ref(false)
const current = ref(null)
const reply = ref('')

function formatTime(v) {
  return v ? String(v).replace('T', ' ').slice(0, 16) : ''
}

async function load(p = 1) {
  page.value = p
  loading.value = true
  try {
    const data = await api.adminFeedback({ page: p, size, status: status.value || undefined })
    list.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

function openReply(row) {
  current.value = row
  reply.value = row.reply || ''
  visible.value = true
}

async function submit() {
  if (!reply.value.trim()) {
    ElMessage.warning(t('admin.feedback.replyRequired'))
    return
  }
  await api.adminReplyFeedback(current.value.id, { reply: reply.value, status: 'processed' })
  ElMessage.success(t('admin.feedback.replied'))
  visible.value = false
  load(page.value)
}

onMounted(() => load(1))
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 10px;
  margin-bottom: 16px;
}

.table-card {
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 14px;
  padding: 18px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.fb-content {
  background: #faf8f2;
  border-radius: 10px;
  padding: 12px;
  font-size: 13px;
  color: #4a5a63;
  margin: 0 0 14px;
  line-height: 1.8;
}
</style>
