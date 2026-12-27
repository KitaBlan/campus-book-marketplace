<template>
  <div class="admin-page">
    <el-tabs v-model="tab" @tab-change="switchTab">
      <el-tab-pane :label="t('admin.reports.tabReports')" name="reports">
        <div class="toolbar">
          <el-select v-model="reportStatus" :placeholder="t('admin.reports.statusPlaceholder')" clearable style="width: 150px" @change="loadReports(1)">
            <el-option v-for="s in statuses" :key="s.value" :label="s.label" :value="s.value" />
          </el-select>
          <el-button type="primary" @click="loadReports(1)">{{ t('admin.reports.query') }}</el-button>
        </div>
        <el-table :data="reports" v-loading="reportLoading" stripe>
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column :label="t('admin.reports.target')" width="150">
            <template #default="{ row }">{{ targetText(row.targetType) }} #{{ row.targetId }}</template>
          </el-table-column>
          <el-table-column :label="t('admin.reports.reason')" width="110">
            <template #default="{ row }">{{ reasonText(row.reasonCode) }}</template>
          </el-table-column>
          <el-table-column prop="description" :label="t('admin.reports.description')" min-width="220" show-overflow-tooltip />
          <el-table-column prop="reporterId" :label="t('admin.reports.reporter')" width="90" />
          <el-table-column :label="t('common.status')" width="100" align="center">
            <template #default="{ row }">
              <el-tag :type="statusType(row.status)" size="small">{{ statusText(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column :label="t('admin.reports.submittedAt')" width="150">
            <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column :label="t('common.actions')" width="150" fixed="right">
            <template #default="{ row }">
              <template v-if="row.status === 'pending'">
                <el-button text type="primary" size="small" @click="handleReport(row, 'accept')">{{ t('admin.reports.accept') }}</el-button>
                <el-button text type="danger" size="small" @click="handleReport(row, 'reject')">{{ t('admin.reports.reject') }}</el-button>
              </template>
              <span v-else class="done">{{ row.handleNote || t('admin.reports.handled') }}</span>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination background layout="total, prev, pager, next" :total="reportTotal" :page-size="size"
            :current-page="reportPage" @current-change="loadReports" />
        </div>
      </el-tab-pane>

      <el-tab-pane :label="t('admin.reports.tabAppeals')" name="appeals">
        <div class="toolbar">
          <el-select v-model="appealStatus" :placeholder="t('admin.reports.statusPlaceholder')" clearable style="width: 150px" @change="loadAppeals(1)">
            <el-option v-for="s in statuses" :key="s.value" :label="s.label" :value="s.value" />
          </el-select>
          <el-button type="primary" @click="loadAppeals(1)">{{ t('admin.reports.query') }}</el-button>
        </div>
        <el-table :data="appeals" v-loading="appealLoading" stripe>
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column :label="t('admin.reports.appealTarget')" width="150">
            <template #default="{ row }">{{ targetText(row.targetType) }} #{{ row.targetId }}</template>
          </el-table-column>
          <el-table-column prop="reason" :label="t('admin.reports.appealReason')" min-width="240" show-overflow-tooltip />
          <el-table-column prop="userId" :label="t('admin.reports.appellant')" width="90" />
          <el-table-column :label="t('common.status')" width="100" align="center">
            <template #default="{ row }">
              <el-tag :type="statusType(row.status)" size="small">{{ statusText(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column :label="t('admin.reports.submittedAt')" width="150">
            <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column :label="t('common.actions')" width="150" fixed="right">
            <template #default="{ row }">
              <template v-if="row.status === 'pending'">
                <el-button text type="primary" size="small" @click="handleAppeal(row, 'accept')">{{ t('admin.reports.approve') }}</el-button>
                <el-button text type="danger" size="small" @click="handleAppeal(row, 'reject')">{{ t('admin.reports.reject') }}</el-button>
              </template>
              <span v-else class="done">{{ row.handleNote || t('admin.reports.handled') }}</span>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination background layout="total, prev, pager, next" :total="appealTotal" :page-size="size"
            :current-page="appealPage" @current-change="loadAppeals" />
        </div>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '@/api'

const { t } = useI18n()
const tab = ref('reports')
const statuses = computed(() => [
  { label: t('admin.reports.status.pending'), value: 'pending' },
  { label: t('admin.reports.status.accepted'), value: 'accepted' },
  { label: t('admin.reports.status.rejected'), value: 'rejected' }
])
const size = 10

const reports = ref([])
const reportTotal = ref(0)
const reportPage = ref(1)
const reportStatus = ref('pending')
const reportLoading = ref(false)

const appeals = ref([])
const appealTotal = ref(0)
const appealPage = ref(1)
const appealStatus = ref('pending')
const appealLoading = ref(false)

function statusText(s) {
  return statuses.value.find((x) => x.value === s)?.label || s
}

function statusType(s) {
  return { pending: 'warning', accepted: 'success', rejected: 'danger' }[s] || 'info'
}

function targetText(type) {
  const map = {
    book: t('admin.reports.targetTypes.book'),
    review: t('admin.reports.targetTypes.review'),
    message: t('admin.reports.targetTypes.message'),
    user: t('admin.reports.targetTypes.user')
  }
  return map[type] || type
}

function reasonText(r) {
  const map = {
    spam: t('bookDetail.reason.spam'),
    fraud: t('bookDetail.reason.fraud'),
    abuse: t('bookDetail.reason.abuse'),
    porn: t('bookDetail.reason.porn'),
    illegal: t('bookDetail.reason.illegal'),
    other: t('bookDetail.reason.other')
  }
  return map[r] || r
}

function formatTime(v) {
  return v ? String(v).replace('T', ' ').slice(0, 16) : ''
}

async function loadReports(p = 1) {
  reportPage.value = p
  reportLoading.value = true
  try {
    const data = await api.adminReports({ status: reportStatus.value || undefined, page: p, size })
    reports.value = data.records
    reportTotal.value = data.total
  } finally {
    reportLoading.value = false
  }
}

async function loadAppeals(p = 1) {
  appealPage.value = p
  appealLoading.value = true
  try {
    const data = await api.adminAppeals({ status: appealStatus.value || undefined, page: p, size })
    appeals.value = data.records
    appealTotal.value = data.total
  } finally {
    appealLoading.value = false
  }
}

function switchTab(name) {
  if (name === 'reports') loadReports(1)
  else loadAppeals(1)
}

async function handleReport(row, action) {
  const accept = action === 'accept'
  const { value } = await ElMessageBox.prompt(
    accept ? t('admin.reports.acceptPrompt') : t('admin.reports.rejectPrompt'),
    accept ? t('admin.reports.acceptTitle') : t('admin.reports.rejectTitle'),
    { inputType: 'textarea', confirmButtonText: t('common.confirm'), cancelButtonText: t('common.cancel') }
  )
  await api.adminHandleReport(row.id, { action, note: value || '' })
  ElMessage.success(t('admin.reports.reportHandled'))
  loadReports(reportPage.value)
}

async function handleAppeal(row, action) {
  const accept = action === 'accept'
  const { value } = await ElMessageBox.prompt(
    accept ? t('admin.reports.appealAcceptPrompt') : t('admin.reports.rejectPrompt'),
    accept ? t('admin.reports.appealAcceptTitle') : t('admin.reports.appealRejectTitle'),
    { inputType: 'textarea', confirmButtonText: t('common.confirm'), cancelButtonText: t('common.cancel') }
  )
  await api.adminHandleAppeal(row.id, { action, note: value || '' })
  ElMessage.success(t('admin.reports.appealHandled'))
  loadAppeals(appealPage.value)
}

onMounted(() => {
  loadReports(1)
})
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 10px;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.table-card,
.el-tabs {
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

.done {
  font-size: 12px;
  color: var(--muted);
}
</style>
