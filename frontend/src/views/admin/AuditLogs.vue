<template>
  <div class="admin-page">
    <div class="toolbar">
      <el-select v-model="action" :placeholder="t('admin.logs.actionPlaceholder')" clearable style="width: 220px" @change="load(1)">
        <el-option v-for="a in actions" :key="a.value" :label="a.label" :value="a.value" />
      </el-select>
      <el-button type="primary" @click="load(1)">{{ t('admin.reports.query') }}</el-button>
      <span class="hint">{{ t('admin.logs.hint') }}</span>
    </div>

    <div class="table-card">
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="adminId" :label="t('admin.logs.admin')" width="80" />
        <el-table-column :label="t('admin.logs.actionType')" width="180">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ actionLabel(row.action) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="targetType" :label="t('admin.logs.target')" width="145" />
        <el-table-column prop="targetId" :label="t('admin.logs.targetId')" width="90" />
        <el-table-column prop="detail" :label="t('admin.logs.detail')" min-width="260" show-overflow-tooltip />
        <el-table-column prop="ip" :label="t('admin.logs.ip')" width="120" />
        <el-table-column prop="createdAt" :label="t('admin.logs.createdAt')" width="150">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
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
import api from '@/api'

const { t } = useI18n()
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = 10
const action = ref('')
const loading = ref(false)

const actions = computed(() => [
  { label: t('admin.logs.actions.bookApprove'), value: 'BOOK_APPROVE' },
  { label: t('admin.logs.actions.bookReject'), value: 'BOOK_REJECT' },
  { label: t('admin.logs.actions.bookRepublish'), value: 'BOOK_REPUBLISH' },
  { label: t('admin.logs.actions.userDisable'), value: 'USER_DISABLE' },
  { label: t('admin.logs.actions.userEnable'), value: 'USER_ENABLE' },
  { label: t('admin.logs.actions.announcementPublish'), value: 'ANNOUNCEMENT_PUBLISH' },
  { label: t('admin.logs.actions.announcementUpdate'), value: 'ANNOUNCEMENT_UPDATE' },
  { label: t('admin.logs.actions.announcementDelete'), value: 'ANNOUNCEMENT_DELETE' },
  { label: t('admin.logs.actions.categorySave'), value: 'CATEGORY_SAVE' },
  { label: t('admin.logs.actions.feedbackReply'), value: 'FEEDBACK_REPLY' },
  { label: t('admin.logs.actions.orderTimeoutScan'), value: 'ORDER_TIMEOUT_SCAN' }
])

function actionLabel(v) {
  return actions.value.find((a) => a.value === v)?.label || v
}

function formatTime(v) {
  return v ? String(v).replace('T', ' ').slice(0, 16) : ''
}

async function load(p = 1) {
  page.value = p
  loading.value = true
  try {
    const data = await api.adminAuditLogs({ page: p, size, action: action.value || undefined })
    list.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

onMounted(() => load(1))
</script>

<style scoped>
.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}

.hint {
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
