<template>
  <div class="admin-page">
    <el-tabs v-model="tab" @tab-change="load(1)">
      <el-tab-pane :label="t('admin.bookAudit.tabPending')" name="pending" />
      <el-tab-pane :label="t('admin.bookAudit.tabAudited')" name="audited" />
    </el-tabs>

    <div class="toolbar">
      <el-input v-model="keyword" :placeholder="t('admin.bookAudit.searchPlaceholder')" clearable style="width: 260px"
        @keyup.enter="load(1)" @clear="load(1)">
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>
      <el-button type="primary" @click="load(1)">{{ t('common.search') }}</el-button>
    </div>

    <div class="table-card">
      <el-table :data="books" v-loading="loading" stripe>
        <el-table-column :label="t('admin.bookAudit.cover')" width="80">
          <template #default="{ row }">
            <img v-if="row.coverImage" :src="row.coverImage" class="cover" alt="" />
          </template>
        </el-table-column>
        <el-table-column prop="title" :label="t('admin.bookAudit.bookTitle')" min-width="210" show-overflow-tooltip />
        <el-table-column prop="sellerNickname" :label="t('admin.bookAudit.seller')" width="110" />
        <el-table-column :label="t('admin.bookAudit.category')" width="120">
          <template #default="{ row }">{{ row.categoryName }}</template>
        </el-table-column>
        <el-table-column :label="t('admin.bookAudit.price')" width="100">
          <template #default="{ row }">¥{{ Number(row.price).toFixed(2) }}</template>
        </el-table-column>
        <el-table-column :label="t('admin.bookAudit.condition')" width="80" align="center">
          <template #default="{ row }">{{ t('common.conditionNew', { level: row.conditionLevel }) }}</template>
        </el-table-column>
        <el-table-column :label="t('common.status')" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" :label="t('admin.bookAudit.submittedAt')" width="160">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column :label="t('common.actions')" width="190" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 'pending'" size="small" type="success" link @click="approve(row)">{{ t('admin.bookAudit.approve') }}</el-button>
            <el-button v-if="row.status === 'pending'" size="small" type="danger" link @click="openReject(row)">{{ t('admin.bookAudit.reject') }}</el-button>
            <el-button v-if="['off_shelf', 'rejected'].includes(row.status)" size="small" type="primary" link
              @click="republish(row)">{{ t('admin.bookAudit.republish') }}</el-button>
            <el-button size="small" text @click="$router.push(`/book/${row.id}`)">{{ t('myBooks.view') }}</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination background layout="total, prev, pager, next" :total="total" :page-size="size"
          :current-page="page" @current-change="load" />
      </div>
    </div>

    <el-dialog v-model="rejectVisible" :title="t('admin.bookAudit.rejectTitle')" width="440px">
      <p class="dialog-book">《{{ current?.title }}》</p>
      <el-input v-model="reason" type="textarea" :rows="3" maxlength="200" show-word-limit
        :placeholder="t('admin.bookAudit.rejectPlaceholder')" />
      <template #footer>
        <el-button @click="rejectVisible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="danger" @click="reject">{{ t('admin.bookAudit.confirmReject') }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '@/api'

const { t } = useI18n()
const tab = ref('pending')
const books = ref([])
const total = ref(0)
const page = ref(1)
const size = 10
const keyword = ref('')
const loading = ref(false)
const rejectVisible = ref(false)
const current = ref(null)
const reason = ref('')

function statusLabel(s) {
  const map = {
    pending: t('admin.bookAudit.status.pending'),
    approved: t('admin.bookAudit.status.approved'),
    rejected: t('admin.bookAudit.status.rejected'),
    off_shelf: t('admin.bookAudit.status.offShelf'),
    sold: t('admin.bookAudit.status.sold')
  }
  return map[s] || s
}

function statusType(s) {
  return { pending: 'warning', approved: 'success', rejected: 'danger', off_shelf: 'info', sold: 'info' }[s] || 'info'
}

function formatTime(v) {
  return v ? String(v).replace('T', ' ').slice(0, 16) : ''
}

async function load(p = 1) {
  page.value = p
  loading.value = true
  try {
    const data = await api.adminBooks({ page: p, size, status: tab.value, keyword: keyword.value || undefined })
    books.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

async function approve(row) {
  await ElMessageBox.confirm(t('admin.bookAudit.approveConfirm', { title: row.title }), t('admin.bookAudit.approveTitle'), { type: 'success' })
  await api.adminAuditBook(row.id, { action: 'approve' })
  ElMessage.success(t('admin.bookAudit.approved'))
  load(page.value)
}

function openReject(row) {
  current.value = row
  reason.value = ''
  rejectVisible.value = true
}

async function reject() {
  if (!reason.value.trim()) {
    ElMessage.warning(t('admin.bookAudit.rejectReasonRequired'))
    return
  }
  await api.adminAuditBook(current.value.id, { action: 'reject', reason: reason.value })
  ElMessage.success(t('admin.bookAudit.rejected'))
  rejectVisible.value = false
  load(page.value)
}

async function republish(row) {
  await api.adminAuditBook(row.id, { action: 'republish' })
  ElMessage.success(t('admin.bookAudit.republished'))
  load(page.value)
}

onMounted(() => load(1))
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 10px;
  margin: 4px 0 16px;
}

.table-card {
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 14px;
  padding: 18px;
}

.cover {
  width: 42px;
  height: 56px;
  object-fit: cover;
  border-radius: 4px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.dialog-book {
  font-weight: 600;
  margin: 0 0 12px;
}
</style>
