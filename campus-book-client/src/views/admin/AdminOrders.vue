<template>
  <div class="admin-orders page-container">
    <h2 class="page-title">订单管理</h2>

    <div class="toolbar">
      <el-input
        v-model="searchKeyword"
        placeholder="搜索订单号"
        clearable
        style="width: 220px"
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      />
      <el-select v-model="statusFilter" placeholder="订单状态" clearable style="width: 140px" @change="handleSearch">
        <el-option label="全部" value="" />
        <el-option label="待付款" value="pending" />
        <el-option label="已付款" value="paid" />
        <el-option label="已发货" value="shipped" />
        <el-option label="已收货" value="received" />
        <el-option label="已完成" value="completed" />
        <el-option label="已取消" value="cancelled" />
      </el-select>
      <el-button type="primary" @click="handleSearch" :icon="Search">搜索</el-button>
    </div>

    <el-table
      :data="orders"
      v-loading="loading"
      stripe
      style="width: 100%"
      border
    >
      <template #empty>
        <el-empty description="暂无订单数据" />
      </template>
      <el-table-column prop="orderNo" label="订单号" width="180" />
      <el-table-column label="商品" min-width="200">
        <template #default="{ row }">
          <div class="order-book-info">
            <el-image
              :src="row.bookCover || ''"
              fit="cover"
              style="width: 40px; height: 50px; border-radius: 4px;"
            >
              <template #error>
                <div class="thumb-placeholder" />
              </template>
            </el-image>
            <span class="order-book-title">{{ row.bookTitle }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="买家" width="120">
        <template #default="{ row }">
          {{ row.buyerName || '未知' }}
        </template>
      </el-table-column>
      <el-table-column label="卖家" width="120">
        <template #default="{ row }">
          {{ row.sellerName || '未知' }}
        </template>
      </el-table-column>
      <el-table-column label="金额" width="100" align="center">
        <template #default="{ row }">
          <span style="color: #ef4444; font-weight: 600;">&yen;{{ row.amount }}</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }">
          <el-tag :type="statusTag(row.status)" size="small">
            {{ statusLabel(row.status) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="下单时间" width="170">
        <template #default="{ row }">
          {{ formatDate(row.createTime) }}
        </template>
      </el-table-column>
      <el-table-column label="操作" width="120" align="center">
        <template #default="{ row }">
          <el-button size="small" text type="primary" @click="viewOrderDetail(row)">详情</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination-wrapper" v-if="total > 0">
      <el-pagination
        v-model:current-page="page"
        :page-size="pageSize"
        :total="total"
        layout="total, prev, pager, next, jumper"
        @current-change="fetchOrders"
      />
    </div>

    <el-dialog v-model="detailDialog.visible" title="订单详情" width="600px">
      <el-descriptions :column="2" border v-if="detailDialog.order">
        <el-descriptions-item label="订单号" :span="2">{{ detailDialog.order.orderNo }}</el-descriptions-item>
        <el-descriptions-item label="书籍">{{ detailDialog.order.bookTitle }}</el-descriptions-item>
        <el-descriptions-item label="金额">&yen;{{ detailDialog.order.amount }}</el-descriptions-item>
        <el-descriptions-item label="买家">{{ detailDialog.order.buyerName }}</el-descriptions-item>
        <el-descriptions-item label="卖家">{{ detailDialog.order.sellerName }}</el-descriptions-item>
        <el-descriptions-item label="状态" :span="2">
          <el-tag :type="statusTag(detailDialog.order.status)">{{ statusLabel(detailDialog.order.status) }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="下单时间" :span="2">{{ formatDate(detailDialog.order.createTime) }}</el-descriptions-item>
        <el-descriptions-item label="备注" :span="2" v-if="detailDialog.order.remark">{{ detailDialog.order.remark }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { Search } from '@element-plus/icons-vue'
import { getAdminOrders } from '@/api/order'

const orders = ref([])
const loading = ref(false)
const total = ref(0)
const page = ref(1)
const pageSize = ref(15)
const searchKeyword = ref('')
const statusFilter = ref('')

const detailDialog = ref({
  visible: false,
  order: null
})

onMounted(() => {
  fetchOrders()
})

function statusTag(status) {
  const map = {
    pending: 'warning',
    paid: 'primary',
    shipped: 'warning',
    received: 'success',
    completed: 'success',
    cancelled: 'info'
  }
  return map[status] || 'info'
}

function statusLabel(status) {
  const map = {
    pending: '待付款',
    paid: '已付款',
    shipped: '已发货',
    received: '已收货',
    completed: '已完成',
    cancelled: '已取消'
  }
  return map[status] || status || '未知'
}

async function fetchOrders() {
  loading.value = true
  try {
    const params = {
      page: page.value,
      pageSize: pageSize.value
    }
    if (searchKeyword.value) params.keyword = searchKeyword.value
    if (statusFilter.value) params.status = statusFilter.value

    const res = await getAdminOrders(params)
    const data = res.data
    if (data.records) {
      orders.value = data.records
      total.value = data.total || 0
    } else {
      orders.value = []
      total.value = 0
    }
  } catch {
    orders.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  page.value = 1
  fetchOrders()
}

function viewOrderDetail(row) {
  detailDialog.value.order = row
  detailDialog.value.visible = true
}

function formatDate(dateStr) {
  if (!dateStr) return ''
  return new Date(dateStr).toLocaleString('zh-CN')
}
</script>

<style scoped lang="scss">
.admin-orders {
  max-width: 1100px;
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
  flex-wrap: wrap;
}

.order-book-info {
  display: flex;
  align-items: center;
  gap: 10px;
}

.order-book-title {
  font-size: 14px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.thumb-placeholder {
  width: 40px;
  height: 50px;
  border-radius: 4px;
  background: #f5f5f5;
}

.pagination-wrapper {
  display: flex;
  justify-content: center;
  margin-top: 20px;
}
</style>
