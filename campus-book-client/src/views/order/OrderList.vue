<template>
  <div class="order-list page-container">
    <div class="order-header">
      <h2 class="page-title">我的订单</h2>
      <el-radio-group v-model="orderMode" size="small" class="order-mode">
        <el-radio-button value="buyer">我买的</el-radio-button>
        <el-radio-button value="seller">我卖的</el-radio-button>
      </el-radio-group>
    </div>

    <!-- Status Tabs -->
    <el-tabs v-model="activeTab" @tab-change="handleTabChange">
      <el-tab-pane label="全部" name="all" />
      <el-tab-pane label="待付款" name="pending" />
      <el-tab-pane label="已付款" name="paid" />
      <el-tab-pane label="已发货" name="shipped" />
      <el-tab-pane label="已收货" name="received" />
      <el-tab-pane label="已完成" name="completed" />
      <el-tab-pane label="已取消" name="cancelled" />
    </el-tabs>

    <!-- Order List -->
    <div v-loading="loading" class="order-items">
      <div v-if="orders.length === 0" class="empty-state">
        <el-empty :description="orderMode === 'buyer' ? '暂无购买订单' : '暂无出售订单'" />
      </div>

      <el-card v-for="order in orders" :key="order.id" class="order-card" shadow="hover">
        <div class="order-card-header">
          <span class="order-no">订单号：{{ order.orderNo || order.id }}</span>
          <el-tag :type="statusTagType(order.status)" size="small">
            {{ statusLabel(order.status) }}
          </el-tag>
          <span class="order-time">{{ formatDate(order.createTime) }}</span>
        </div>

        <div class="order-card-body">
          <div class="order-book">
            <div class="book-cover-thumb">
              <el-image
                :src="order.bookCover || ''"
                fit="cover"
                style="width: 64px; height: 80px; border-radius: 4px;"
              >
                <template #error>
                  <div class="thumb-placeholder">
                    <el-icon :size="24"><Reading /></el-icon>
                  </div>
                </template>
              </el-image>
            </div>
            <div class="order-book-info">
              <p class="order-book-title">{{ order.bookTitle }}</p>
              <p class="order-price">&yen;{{ order.amount }}</p>
              <p class="order-seller" v-if="orderMode === 'buyer'">
                卖家：{{ order.sellerName || '未知' }}
              </p>
              <p class="order-buyer" v-else>
                买家：{{ order.buyerName || '未知' }}
              </p>
            </div>
          </div>
        </div>

        <div class="order-card-footer">
          <div class="order-actions">
            <template v-if="order.status === 'pending' && orderMode === 'buyer'">
              <el-button type="primary" size="small" @click="payOrder(order)">付款</el-button>
              <el-button size="small" @click="cancelOrderHandler(order)">取消</el-button>
            </template>
            <template v-if="order.status === 'shipped' && orderMode === 'buyer'">
              <el-button type="primary" size="small" @click="confirmReceive(order)">确认收货</el-button>
            </template>
            <template v-if="order.status === 'received' && orderMode === 'buyer'">
              <el-button type="primary" size="small" @click="reviewOrder(order)">评价</el-button>
            </template>
            <template v-if="order.status === 'completed' && orderMode === 'buyer'">
              <el-button size="small" @click="viewReview(order)">查看评价</el-button>
            </template>
            <!-- Seller actions -->
            <template v-if="order.status === 'paid' && orderMode === 'seller'">
              <el-button type="primary" size="small" @click="shipOrder(order)">发货</el-button>
            </template>
            <template v-if="order.status === 'completed' && orderMode === 'seller'">
              <el-button size="small" @click="viewReview(order)">查看评价</el-button>
            </template>
          </div>
        </div>
      </el-card>

      <!-- Pagination -->
      <div class="pagination-wrapper" v-if="total > 0">
        <el-pagination
          v-model:current-page="page"
          :page-size="pageSize"
          :total="total"
          layout="total, prev, pager, next"
          @current-change="fetchOrders"
        />
      </div>
    </div>

    <!-- Review Dialog -->
    <el-dialog v-model="reviewDialog.visible" title="评价" width="500px">
      <el-form :model="reviewDialog">
        <el-form-item label="评分">
          <el-rate v-model="reviewDialog.rating" :max="5" />
        </el-form-item>
        <el-form-item label="评价内容">
          <el-input v-model="reviewDialog.content" type="textarea" :rows="4" placeholder="请输入评价内容" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="reviewDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="reviewDialog.submitting" @click="submitReview">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Reading } from '@element-plus/icons-vue'
import { getOrders, updateOrderStatus, cancelOrder } from '@/api/order'
import { createReview, getReviewByOrderId } from '@/api/review'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()

const orders = ref([])
const loading = ref(false)
const total = ref(0)
const page = ref(1)
const pageSize = ref(10)
const activeTab = ref('all')
const orderMode = ref('buyer')

const reviewDialog = ref({
  visible: false,
  orderId: null,
  rating: 5,
  content: '',
  submitting: false
})

onMounted(() => {
  fetchOrders()
})

watch(orderMode, () => {
  page.value = 1
  fetchOrders()
})

function statusTagType(status) {
  const map = {
    pending: 'warning',
    paid: 'primary',
    shipped: 'warning',
    received: 'success',
    completed: 'success',
    cancelled: 'info',
    refunded: 'danger'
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
    cancelled: '已取消',
    refunded: '已退款'
  }
  return map[status] || status || '未知'
}

async function fetchOrders() {
  loading.value = true
  try {
    const params = {
      page: page.value,
      pageSize: pageSize.value,
      role: orderMode.value
    }
    if (activeTab.value !== 'all') {
      params.status = activeTab.value
    }
    const res = await getOrders(params)
    const data = res.data
    if (Array.isArray(data)) {
      orders.value = data
      total.value = data.length
    } else if (data.records) {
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

function handleTabChange() {
  page.value = 1
  fetchOrders()
}

async function payOrder(order) {
  try {
    await updateOrderStatus(order.id, 'paid')
    ElMessage.success('付款成功')
    fetchOrders()
  } catch {
    ElMessage.error('付款失败')
  }
}

async function shipOrder(order) {
  try {
    await updateOrderStatus(order.id, 'shipped')
    ElMessage.success('已发货')
    fetchOrders()
  } catch {
    ElMessage.error('操作失败')
  }
}

async function confirmReceive(order) {
  try {
    await updateOrderStatus(order.id, 'received')
    ElMessage.success('已确认收货')
    fetchOrders()
  } catch {
    ElMessage.error('操作失败')
  }
}

async function cancelOrderHandler(order) {
  try {
    await ElMessageBox.confirm('确定要取消该订单吗？', '提示')
    await cancelOrder(order.id)
    ElMessage.success('订单已取消')
    fetchOrders()
  } catch {
    // cancelled
  }
}

function reviewOrder(order) {
  reviewDialog.value.orderId = order.id
  reviewDialog.value.rating = 5
  reviewDialog.value.content = ''
  reviewDialog.value.visible = true
}

async function submitReview() {
  if (!reviewDialog.value.content.trim()) {
    ElMessage.warning('请输入评价内容')
    return
  }
  reviewDialog.value.submitting = true
  try {
    await createReview({
      orderId: reviewDialog.value.orderId,
      rating: reviewDialog.value.rating,
      content: reviewDialog.value.content
    })
    await updateOrderStatus(reviewDialog.value.orderId, 'completed')
    ElMessage.success('评价成功')
    reviewDialog.value.visible = false
    fetchOrders()
  } catch {
    ElMessage.error('提交评价失败')
  } finally {
    reviewDialog.value.submitting = false
  }
}

async function viewReview(order) {
  try {
    const res = await getReviewByOrderId(order.id)
    if (res.data) {
      ElMessageBox.alert(
        `评分：${'★'.repeat(res.data.rating)}${'☆'.repeat(5 - res.data.rating)}\n\n${res.data.content || '无评价内容'}`,
        '评价详情',
        { confirmButtonText: '确定' }
      )
    } else {
      ElMessage.info('该订单暂无评价')
    }
  } catch {
    ElMessage.info('查看评价失败')
  }
}

function formatDate(dateStr) {
  if (!dateStr) return ''
  return new Date(dateStr).toLocaleString('zh-CN')
}
</script>

<style scoped lang="scss">
.order-list { padding-top: 16px; max-width: 860px; margin: 0 auto; }

.order-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 20px; }
.page-title { font-size: 22px; font-weight: 700; margin: 0; }

.empty-state { padding: 60px 0; }

.order-card {
  margin-bottom: 14px;
  border-radius: var(--radius-md) !important;
  border: 1px solid var(--border-color) !important;
  transition: all 0.25s;

  &:hover { border-color: var(--primary) !important; box-shadow: var(--shadow-md) !important; }
}

.order-card-header {
  display: flex; align-items: center; gap: 12px;
  padding-bottom: 14px; border-bottom: 1px solid #f1f5f9;
  font-size: 13px;

  .order-no { color: var(--text-secondary); }
  .order-time { margin-left: auto; color: var(--text-secondary); }
}

.order-card-body { padding: 14px 0; }
.order-book { display: flex; gap: 14px; }
.book-cover-thumb { flex-shrink: 0; }

.thumb-placeholder {
  width: 64px; height: 80px; border-radius: 8px;
  background: #f1f5f9; display: flex; align-items: center; justify-content: center;
  color: var(--text-placeholder);
}

.order-book-info { flex: 1; min-width: 0; }
.order-book-title { font-size: 15px; font-weight: 600; margin-bottom: 6px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.order-price { font-size: 16px; font-weight: 700; color: #ef4444; margin-bottom: 4px; }
.order-seller, .order-buyer { font-size: 13px; color: var(--text-secondary); }

.order-card-footer { display: flex; justify-content: flex-end; padding-top: 14px; border-top: 1px solid #f1f5f9; }
.order-actions { display: flex; gap: 8px; }
.pagination-wrapper { display: flex; justify-content: center; margin-top: 24px; }
</style>
