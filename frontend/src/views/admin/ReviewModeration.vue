<template>
  <div class="admin-page">
    <div class="toolbar">
      <el-select v-model="status" :placeholder="t('admin.reviews.statusPlaceholder')" clearable style="width: 160px" @change="load(1)">
        <el-option v-for="s in statuses" :key="s.value" :label="s.label" :value="s.value" />
      </el-select>
      <el-button type="primary" @click="load(1)">{{ t('admin.reports.query') }}</el-button>
      <div class="spacer"></div>
      <span class="tip">{{ t('admin.reviews.tip') }}</span>
    </div>

    <div class="table-card">
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="orderId" :label="t('admin.reviews.orderId')" width="90" />
        <el-table-column :label="t('admin.reviews.rating')" width="150">
          <template #default="{ row }">
            <el-rate :model-value="row.rating" disabled size="small" />
          </template>
        </el-table-column>
        <el-table-column prop="content" :label="t('admin.reviews.content')" min-width="240" show-overflow-tooltip />
        <el-table-column :label="t('common.status')" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="moderationNote" :label="t('admin.reviews.note')" min-width="150" show-overflow-tooltip />
        <el-table-column :label="t('admin.reports.submittedAt')" width="150">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column :label="t('common.actions')" width="150" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="moderate(row, 'approve')">{{ t('admin.bookAudit.approve') }}</el-button>
            <el-button text type="danger" size="small" @click="moderate(row, 'reject')">{{ t('admin.reviews.rejectBtn') }}</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination background layout="total, prev, pager, next" :total="total" :page-size="size"
          :current-page="page" @current-change="load" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '@/api'

const { t } = useI18n()
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = 10
const status = ref('pending')
const loading = ref(false)

const statuses = computed(() => [
  { label: t('admin.reviews.status.pending'), value: 'pending' },
  { label: t('admin.reviews.status.approved'), value: 'approved' },
  { label: t('admin.reviews.status.rejected'), value: 'rejected' }
])

function statusText(s) {
  return statuses.value.find((x) => x.value === s)?.label || s
}

function statusType(s) {
  return { pending: 'warning', approved: 'success', rejected: 'danger' }[s] || 'info'
}

function formatTime(v) {
  return v ? String(v).replace('T', ' ').slice(0, 16) : ''
}

async function load(p = 1) {
  page.value = p
  loading.value = true
  try {
    const data = await api.adminReviews({ status: status.value || undefined, page: p, size })
    list.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

async function moderate(row, action) {
  const accept = action === 'approve'
  const { value } = await ElMessageBox.prompt(
    accept ? t('admin.reviews.approvePrompt') : t('admin.reviews.rejectPrompt'),
    accept ? t('admin.reviews.approveTitle') : t('admin.reviews.rejectTitle'),
    {
      inputPlaceholder: accept ? t('admin.reviews.approvePlaceholder') : t('admin.reviews.rejectPlaceholder'),
      confirmButtonText: t('common.confirm'),
      cancelButtonText: t('common.cancel')
    }
  )
  await api.adminModerateReview(row.id, { action, note: value || '' })
  ElMessage.success(accept ? t('admin.reviews.approved') : t('admin.reviews.rejected'))
  load(page.value)
}

onMounted(() => load(1))
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 10px;
  margin-bottom: 16px;
  align-items: center;
  flex-wrap: wrap;
}

.spacer {
  flex: 1;
}

.tip {
  font-size: 12px;
  color: var(--muted);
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
</style>
