<template>
  <div class="admin-page">
    <div class="toolbar">
      <el-select v-model="status" :placeholder="t('admin.orders.statusPlaceholder')" clearable style="width: 150px" @change="load(1)">
        <el-option v-for="s in statuses" :key="s.value" :label="s.label" :value="s.value" />
      </el-select>
      <el-input v-model="keyword" :placeholder="t('admin.orders.searchPlaceholder')" clearable style="width: 240px"
        @keyup.enter="load(1)" @clear="load(1)">
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>
      <el-button type="primary" @click="load(1)">{{ t('common.search') }}</el-button>
      <div class="spacer"></div>
      <el-tooltip :content="t('admin.orders.scanTip')">
        <el-button @click="scanTimeout"><el-icon><Timer /></el-icon> {{ t('admin.orders.scan') }}</el-button>
      </el-tooltip>
    </div>

    <div class="table-card">
      <el-table :data="orders" v-loading="loading" stripe>
        <el-table-column prop="orderNo" :label="t('orders.orderNoLabel')" width="210" />
        <el-table-column prop="bookTitle" :label="t('orders.book')" min-width="160" show-overflow-tooltip />
        <el-table-column prop="buyerName" :label="t('orders.buyerLabel')" width="95" />
        <el-table-column prop="sellerName" :label="t('orders.sellerLabel')" width="95" />
        <el-table-column :label="t('orders.amount')" width="100">
          <template #default="{ row }">¥{{ Number(row.amount).toFixed(2) }}</template>
        </el-table-column>
        <el-table-column :label="t('common.status')" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" :label="t('admin.orders.createdAt')" width="150">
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
import { ElMessage } from 'element-plus'
import api from '@/api'

const { t } = useI18n()
const orders = ref([])
const total = ref(0)
const page = ref(1)
const size = 10
const status = ref('')
const keyword = ref('')
const loading = ref(false)

const statuses = computed(() => [
  { label: t('orders.status.pending'), value: 'pending' },
  { label: t('orders.status.paid'), value: 'paid' },
  { label: t('orders.status.shipped'), value: 'shipped' },
  { label: t('orders.status.received'), value: 'received' },
  { label: t('orders.status.completed'), value: 'completed' },
  { label: t('orders.status.cancelled'), value: 'cancelled' }
])

function statusLabel(s) {
  return statuses.value.find((x) => x.value === s)?.label || s
}

function statusType(s) {
  return { pending: 'warning', paid: 'primary', shipped: 'primary', received: 'success', completed: 'success', cancelled: 'info' }[s] || 'info'
}

function formatTime(v) {
  return v ? String(v).replace('T', ' ').slice(0, 16) : ''
}

async function load(p = 1) {
  page.value = p
  loading.value = true
  try {
    const data = await api.adminOrders({ page: p, size, status: status.value || undefined, keyword: keyword.value || undefined })
    orders.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

async function scanTimeout() {
  const count = await api.adminScanTimeout()
  ElMessage.success(t('admin.orders.scanDone', { count }))
  load(page.value)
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
</style>
