<template>
  <div class="admin-page">
    <div class="toolbar">
      <el-select v-model="status" :placeholder="t('admin.reviews.statusPlaceholder')" clearable style="width: 160px" @change="load(1)">
        <el-option v-for="s in statuses" :key="s.value" :label="s.label" :value="s.value" />
      </el-select>
      <el-button type="primary" @click="load(1)">{{ t('admin.reports.query') }}</el-button>
      <div class="spacer"></div>
      <span class="tip">{{ t('admin.imageModeration.tip') }}</span>
    </div>

    <div class="table-card">
      <el-table :data="list" v-loading="loading" stripe :empty-text="t('admin.imageModeration.empty')">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column :label="t('admin.imageModeration.preview')" width="110">
          <template #default="{ row }">
            <el-image :src="previewSrc(row)" :preview-src-list="previewList(row)" fit="cover" class="thumb" />
          </template>
        </el-table-column>
        <el-table-column prop="scene" :label="t('admin.imageModeration.scene')" width="110" />
        <el-table-column prop="userId" :label="t('admin.imageModeration.uploader')" width="110" />
        <el-table-column :label="t('common.status')" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="reason" :label="t('admin.reviews.note')" min-width="160" show-overflow-tooltip />
        <el-table-column :label="t('admin.reports.submittedAt')" width="150">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column :label="t('common.actions')" width="150" fixed="right">
          <template #default="{ row }">
            <template v-if="row.status === 'pending'">
              <el-button text type="primary" size="small" @click="review(row, 'approve')">{{ t('admin.bookAudit.approve') }}</el-button>
              <el-button text type="danger" size="small" @click="review(row, 'reject')">{{ t('admin.reviews.rejectBtn') }}</el-button>
            </template>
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
// 待审核/已拒绝图片存放在私有目录，需带管理员令牌拉取后以 blob 预览。
const previews = ref({})

function previewSrc(row) {
  return previews.value[row.id] || (row.status === 'approved' ? row.url : '') || ''
}

function previewList(row) {
  const src = previewSrc(row)
  return src ? [src] : []
}

async function loadPreview(row) {
  if (row.status === 'approved' && row.url) {
    previews.value[row.id] = row.url
    return
  }
  try {
    const blob = await api.adminModerationAssetFile(row.id)
    previews.value[row.id] = URL.createObjectURL(blob)
  } catch (e) {
    previews.value[row.id] = ''
  }
}

const statuses = computed(() => [
  { label: t('admin.reviews.status.pending'), value: 'pending' },
  { label: t('admin.reviews.status.approved'), value: 'approved' },
  { label: t('admin.reviews.status.rejected'), value: 'rejected' }
])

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
    Object.values(previews.value).forEach((url) => url.startsWith('blob:') && URL.revokeObjectURL(url))
    previews.value = {}
    const data = await api.adminModerationAssets({ status: status.value || undefined, page: p, size })
    list.value = data.records
    total.value = data.total
    list.value.forEach(loadPreview)
  } finally {
    loading.value = false
  }
}

async function review(row, action) {
  const accept = action === 'approve'
  await ElMessageBox.confirm(
    accept ? t('admin.reviews.approvePrompt') : t('admin.reviews.rejectPrompt'),
    accept ? t('admin.reviews.approveTitle') : t('admin.reviews.rejectTitle'),
    {
      confirmButtonText: t('common.confirm'),
      cancelButtonText: t('common.cancel')
    }
  )
  await api.adminReviewModerationAsset(row.id, { action, note: '' })
  ElMessage.success(t('admin.imageModeration.reviewed'))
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

.thumb {
  width: 64px;
  height: 64px;
  border-radius: 8px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
