<template>
  <div class="admin-page">
    <div class="toolbar">
      <el-select v-model="status" :placeholder="t('admin.afterSales.statusPlaceholder')" clearable style="width: 160px" @change="load(1)">
        <el-option v-for="s in statuses" :key="s.value" :label="s.label" :value="s.value" />
      </el-select>
      <el-input v-model="keyword" :placeholder="t('admin.afterSales.searchPlaceholder')" clearable style="width: 220px"
        @keyup.enter="load(1)" @clear="load(1)">
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>
      <el-button type="primary" @click="load(1)">{{ t('common.search') }}</el-button>
      <div class="spacer"></div>
      <el-button @click="load(page)">{{ t('common.refresh') }}</el-button>
    </div>

    <div class="table-card">
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column prop="afterSaleNo" :label="t('admin.afterSales.asNo')" width="200" show-overflow-tooltip />
        <el-table-column prop="orderNo" :label="t('orders.orderNoLabel')" width="138" show-overflow-tooltip />
        <el-table-column prop="bookTitle" :label="t('orders.book')" min-width="90" show-overflow-tooltip />
        <el-table-column :label="t('admin.afterSales.buyerSeller')" width="125" show-overflow-tooltip>
          <template #default="{ row }">{{ row.buyerName }} / {{ row.sellerName }}</template>
        </el-table-column>
        <el-table-column :label="t('orders.type')" width="80">
          <template #default="{ row }">{{ typeText(row.type) }}</template>
        </el-table-column>
        <el-table-column :label="t('orders.amount')" width="82">
          <template #default="{ row }">¥{{ Number(row.amount).toFixed(2) }}</template>
        </el-table-column>
        <el-table-column :label="t('common.status')" width="112" align="center">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="t('admin.afterSales.appliedAt')" width="140">
          <template #default="{ row }">{{ formatTime(row.appliedAt) }}</template>
        </el-table-column>
        <el-table-column :label="t('common.actions')" width="90" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="openDetail(row)">{{ t('admin.afterSales.detailArbitrate') }}</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination background layout="total, prev, pager, next" :total="total" :page-size="size"
          :current-page="page" @current-change="load" />
      </div>
    </div>

    <el-drawer v-model="detailVisible" :title="t('admin.afterSales.detailTitle')" size="560px">
      <div v-loading="detailLoading" v-if="detail">
        <el-descriptions :column="1" border size="small">
          <el-descriptions-item :label="t('admin.afterSales.asNo')">{{ detail.afterSaleNo }}</el-descriptions-item>
          <el-descriptions-item :label="t('admin.afterSales.relatedOrder')">{{ detail.orderNo }}</el-descriptions-item>
          <el-descriptions-item :label="t('orders.book')">{{ detail.bookTitle }}</el-descriptions-item>
          <el-descriptions-item :label="t('admin.afterSales.buyerSeller')">{{ detail.buyerName }} / {{ detail.sellerName }}</el-descriptions-item>
          <el-descriptions-item :label="t('orders.type')">{{ typeText(detail.type) }}</el-descriptions-item>
          <el-descriptions-item :label="t('orders.reason')">{{ reasonText(detail.reasonCode) }}</el-descriptions-item>
          <el-descriptions-item :label="t('admin.afterSales.applyAmount')">¥{{ Number(detail.amount).toFixed(2) }}</el-descriptions-item>
          <el-descriptions-item :label="t('common.status')">
            <el-tag :type="statusType(detail.status)" size="small">{{ statusText(detail.status) }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item :label="t('admin.afterSales.description')">{{ detail.description || '—' }}</el-descriptions-item>
          <el-descriptions-item :label="t('admin.afterSales.sellerReply')">{{ detail.sellerReply || '—' }}</el-descriptions-item>
          <el-descriptions-item :label="t('admin.afterSales.returnLogistics')">
            {{ detail.returnCarrier ? `${detail.returnCarrier} ${detail.returnTrackingNo}` : '—' }}
          </el-descriptions-item>
          <el-descriptions-item :label="t('admin.afterSales.arbitrateNote')">{{ detail.arbitrateNote || '—' }}</el-descriptions-item>
        </el-descriptions>

        <div class="evidence" v-if="detail.images?.length">
          <img v-for="img in detail.images" :key="img" :src="img" :alt="t('orders.afterSale.evidenceAlt')" />
        </div>

        <h4 class="section">{{ t('admin.afterSales.timeline') }}</h4>
        <el-timeline v-if="detail.events?.length">
          <el-timeline-item v-for="e in detail.events" :key="e.id" :timestamp="formatTime(e.createdAt)" placement="top">
            <div class="event">
              <strong>{{ roleText(e.actorRole) }} · {{ actionText(e.action) }}</strong>
              <p>{{ e.content || '—' }}</p>
            </div>
          </el-timeline-item>
        </el-timeline>
        <el-empty v-else :description="t('admin.afterSales.noEvents')" :image-size="60" />

        <div class="drawer-actions" v-if="canArbitrate(detail)">
          <el-button type="primary" @click="openArbitrate(detail)">{{ t('admin.afterSales.arbitrate') }}</el-button>
        </div>
      </div>
    </el-drawer>

    <el-dialog v-model="arbitrateVisible" :title="t('admin.afterSales.arbitrateTitle')" width="460px">
      <el-form label-width="90px" v-if="current">
        <el-form-item :label="t('admin.afterSales.asNo')">
          <span>{{ current.afterSaleNo }}</span>
        </el-form-item>
        <el-form-item :label="t('admin.afterSales.applyAmount')">
          <span>¥{{ Number(current.amount).toFixed(2) }}</span>
        </el-form-item>
        <el-form-item :label="t('admin.afterSales.result')">
          <el-radio-group v-model="arbitrateForm.result">
            <el-radio value="refund">{{ t('admin.afterSales.resultRefund') }}</el-radio>
            <el-radio value="partial_refund">{{ t('admin.afterSales.resultPartial') }}</el-radio>
            <el-radio value="reject">{{ t('admin.afterSales.resultReject') }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item :label="t('orders.afterSale.amountLabel')" v-if="arbitrateForm.result !== 'reject'">
          <el-input-number v-model="arbitrateForm.amount" :min="0.01" :max="Number(current.amount)"
            :precision="2" :step="1" style="width: 180px" />
        </el-form-item>
        <el-form-item :label="t('admin.afterSales.arbitrateNote')">
          <el-input v-model="arbitrateForm.note" type="textarea" :rows="3" maxlength="500" show-word-limit
            :placeholder="t('admin.afterSales.notePlaceholder')" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="arbitrateVisible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="submitting" @click="submitArbitrate">{{ t('admin.afterSales.submitArbitrate') }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import api from '@/api'

const { t } = useI18n()
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = 10
const status = ref('')
const keyword = ref('')
const loading = ref(false)
const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref(null)
const arbitrateVisible = ref(false)
const submitting = ref(false)
const current = ref(null)

const arbitrateForm = reactive({ result: 'refund', amount: 0, note: '' })

const statuses = computed(() => [
  { label: t('orders.afterSale.status.applied'), value: 'applied' },
  { label: t('orders.afterSale.status.sellerRejected'), value: 'seller_rejected' },
  { label: t('orders.afterSale.status.returning'), value: 'returning' },
  { label: t('orders.afterSale.status.returned'), value: 'returned' },
  { label: t('orders.afterSale.status.arbitrating'), value: 'arbitrating' },
  { label: t('orders.afterSale.status.refunded'), value: 'refunded' },
  { label: t('orders.afterSale.status.refundFailed'), value: 'refund_failed' },
  { label: t('orders.afterSale.status.arbitrated'), value: 'arbitrated' },
  { label: t('orders.afterSale.status.closed'), value: 'closed' }
])

function statusText(s) {
  return statuses.value.find((x) => x.value === s)?.label || s
}

function statusType(s) {
  return {
    applied: 'warning',
    seller_rejected: 'danger',
    returning: 'primary',
    returned: 'primary',
    arbitrating: 'warning',
    refunded: 'success',
    refund_failed: 'danger',
    arbitrated: 'info',
    closed: 'info'
  }[s] || 'info'
}

function typeText(type) {
  const map = {
    refund_only: t('orders.afterSale.type.refundOnly'),
    return_refund: t('orders.afterSale.type.returnRefund'),
    dispute: t('orders.afterSale.type.dispute')
  }
  return map[type] || type
}

function reasonText(r) {
  const map = {
    not_received: t('admin.afterSales.reason.notReceived'),
    damaged: t('admin.afterSales.reason.damaged'),
    description_mismatch: t('admin.afterSales.reason.mismatch'),
    other: t('admin.afterSales.reason.other')
  }
  return map[r] || r
}

function roleText(role) {
  const map = {
    buyer: t('orders.buyerLabel'),
    seller: t('orders.sellerLabel'),
    admin: t('orders.afterSale.actor.platform'),
    system: t('orders.afterSale.actor.system')
  }
  return map[role] || role
}

function actionText(action) {
  const map = {
    applied: t('orders.afterSale.event.applied'),
    approved: t('orders.afterSale.event.approved'),
    rejected: t('orders.afterSale.event.rejected'),
    return_shipped: t('orders.afterSale.event.returnShipped'),
    return_confirmed: t('orders.afterSale.event.returnConfirmed'),
    escalated: t('orders.afterSale.event.escalated'),
    arbitrated: t('orders.afterSale.event.arbitrated'),
    cancelled: t('orders.afterSale.event.cancelled'),
    evidence: t('orders.afterSale.event.evidence')
  }
  return map[action] || action
}

function formatTime(v) {
  return v ? String(v).replace('T', ' ').slice(0, 16) : ''
}

function canArbitrate(item) {
  return ['arbitrating', 'applied', 'seller_rejected', 'returning', 'returned'].includes(item.status)
}

async function load(p = 1) {
  page.value = p
  loading.value = true
  try {
    const data = await api.adminAfterSales({
      status: status.value || undefined,
      keyword: keyword.value || undefined,
      page: p,
      size
    })
    list.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

async function openDetail(row) {
  detailVisible.value = true
  detailLoading.value = true
  try {
    detail.value = await api.afterSaleDetail(row.id)
  } finally {
    detailLoading.value = false
  }
}

function openArbitrate(item) {
  current.value = item
  Object.assign(arbitrateForm, { result: 'refund', amount: Number(item.amount), note: '' })
  arbitrateVisible.value = true
}

async function submitArbitrate() {
  if (!arbitrateForm.note.trim()) {
    ElMessage.warning(t('admin.afterSales.noteRequired'))
    return
  }
  submitting.value = true
  try {
    const payload = {
      result: arbitrateForm.result,
      note: arbitrateForm.note.trim()
    }
    if (arbitrateForm.result !== 'reject') payload.amount = arbitrateForm.amount
    await api.adminArbitrate(current.value.id, payload)
    ElMessage.success(t('admin.afterSales.submitted'))
    arbitrateVisible.value = false
    await load(page.value)
    if (detail.value?.id === current.value.id) {
      detail.value = await api.afterSaleDetail(current.value.id)
    }
  } finally {
    submitting.value = false
  }
}

onMounted(() => load(1))
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 10px;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.spacer {
  flex: 1;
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

.evidence {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  margin-top: 14px;
}

.evidence img {
  width: 88px;
  height: 88px;
  object-fit: cover;
  border-radius: 8px;
  border: 1px solid var(--line);
}

.section {
  font-size: 14px;
  margin: 20px 0 12px;
}

.event strong {
  font-size: 13px;
}

.event p {
  margin: 4px 0 0;
  font-size: 12px;
  color: #4a5a63;
}

.drawer-actions {
  margin-top: 18px;
  border-top: 1px dashed var(--line);
  padding-top: 16px;
}
</style>
