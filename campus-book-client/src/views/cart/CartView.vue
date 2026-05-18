<template>
  <div class="cart-view page-container">
    <h2 class="page-title">购物车</h2>

    <div v-loading="loading" class="cart-content">
      <!-- Empty State -->
      <div v-if="cartItems.length === 0 && !loading" class="empty-state">
        <el-empty description="购物车是空的">
          <el-button type="primary" @click="$router.push('/')">去逛逛</el-button>
        </el-empty>
      </div>

      <!-- Cart Items -->
      <template v-else>
        <div class="cart-items">
          <div v-for="item in cartItems" :key="item.bookId || item.id" class="cart-item" :class="{ unavailable: item.status !== 'approved' }">
            <el-checkbox v-model="item.checked" :disabled="item.status !== 'approved'" @change="updateSelection" />
            <div class="item-cover">
              <el-image
                :src="item.coverImage || item.book?.coverImage || ''"
                fit="cover"
                style="width: 80px; height: 100px; border-radius: 6px;"
              >
                <template #error>
                  <div class="cover-placeholder">
                    <el-icon :size="28"><Reading /></el-icon>
                  </div>
                </template>
              </el-image>
            </div>
            <div class="item-info">
              <p class="item-title">{{ item.title }}</p>
              <p class="item-author">{{ item.author }}</p>
              <el-tag v-if="item.status !== 'approved'" size="small" type="warning" style="margin-top: 4px">
                {{ item.status === 'sold' ? '已售出' : '已下架' }}
              </el-tag>
            </div>
            <div class="item-price">
              <span class="price">&yen;{{ item.price }}</span>
            </div>
            <el-button
              text
              type="danger"
              :icon="Delete"
              @click="removeItem(item)"
              class="remove-btn"
            />
          </div>
        </div>

        <!-- Bottom Bar -->
        <div class="cart-bottom">
          <el-checkbox v-model="allSelected" @change="toggleAll" class="select-all">
            全选
          </el-checkbox>
          <div class="bottom-right">
            <div class="total-section">
              <span class="total-label">合计：</span>
              <span class="total-price">&yen;{{ totalPrice }}</span>
            </div>
            <el-button
              type="primary"
              size="large"
              :disabled="selectedItems.length === 0"
              :loading="checkoutLoading"
              @click="checkout"
            >
              结算 ({{ selectedItems.length }})
            </el-button>
          </div>
        </div>
      </template>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Reading, Delete } from '@element-plus/icons-vue'
import { getCart, removeFromCart, clearCart } from '@/api/cart'
import { createOrdersBatch } from '@/api/order'

const router = useRouter()
const cartItems = ref([])
const loading = ref(false)
const checkoutLoading = ref(false)
const allSelected = ref(false)

onMounted(() => {
  fetchCart()
})

const selectedItems = computed(() => cartItems.value.filter(item => item.checked))

const totalPrice = computed(() => {
  return selectedItems.value.reduce((sum, item) => {
    return sum + (item.price || item.book?.price || 0)
  }, 0).toFixed(2)
})

async function fetchCart() {
  loading.value = true
  try {
    const res = await getCart()
    const items = res.data || []
    cartItems.value = items.map(item => ({
      ...item,
      checked: false
    }))
  } catch {
    cartItems.value = []
  } finally {
    loading.value = false
  }
}

function updateSelection() {
  allSelected.value = cartItems.value.every(item => item.checked)
}

function toggleAll(val) {
  cartItems.value.forEach(item => {
    item.checked = val
  })
}

async function removeItem(item) {
  try {
    await ElMessageBox.confirm('确定要从购物车中移除该商品吗？', '提示')
    await removeFromCart(item.bookId || item.id)
    cartItems.value = cartItems.value.filter(i => (i.bookId || i.id) !== (item.bookId || item.id))
    ElMessage.success('已移除')
  } catch {
    // cancelled
  }
}

async function checkout() {
  if (selectedItems.value.length === 0) {
    ElMessage.warning('请选择要结算的商品')
    return
  }
  checkoutLoading.value = true
  try {
    const bookIds = selectedItems.value.map(item => item.bookId || item.id)
    await createOrdersBatch(bookIds)
    for (const bookId of bookIds) {
      try { await removeFromCart(bookId) } catch { /* ignore */ }
    }
    ElMessage.success('下单成功')
    router.push('/orders')
  } catch {
    ElMessage.error('下单失败，请重试')
  } finally {
    checkoutLoading.value = false
  }
}
</script>

<style scoped lang="scss">
.cart-view {
  max-width: 860px;
  margin: 0 auto;
  padding-top: 16px;
}

.page-title {
  font-size: 22px;
  font-weight: 600;
  margin-bottom: 20px;
}

.empty-state {
  padding: 80px 0;
}

.cart-items {
  margin-bottom: 80px;
  padding-bottom: 80px;
}

.cart-item {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 16px;
  background: #fff;
  border-radius: 8px;
  margin-bottom: 12px;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06);
  transition: box-shadow 0.2s;

  &:hover {
    box-shadow: 0 2px 12px rgba(0, 0, 0, 0.1);
  }

  &.unavailable {
    opacity: 0.6;
    background: #fef0f0;
  }
}

.item-cover {
  flex-shrink: 0;
}

.cover-placeholder {
  width: 80px;
  height: 100px;
  border-radius: 6px;
  background: #f5f5f5;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--text-placeholder);
}

.item-info {
  flex: 1;
  min-width: 0;
}

.item-title {
  font-size: 15px;
  font-weight: 500;
  margin-bottom: 4px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.item-author {
  font-size: 13px;
  color: var(--text-secondary);
  margin-bottom: 4px;
}

.item-seller {
  font-size: 12px;
  color: var(--text-secondary);
}

.item-price {
  flex-shrink: 0;

  .price {
    font-size: 18px;
    font-weight: 700;
    color: #f56c6c;
  }
}

.remove-btn {
  flex-shrink: 0;
}

.cart-bottom {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  background: #fff;
  border-top: 1px solid var(--border-color);
  padding: 12px 24px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  box-shadow: 0 -2px 8px rgba(0, 0, 0, 0.06);
  z-index: 100;
}

.bottom-right {
  display: flex;
  align-items: center;
  gap: 20px;
}

.total-section {
  display: flex;
  align-items: baseline;
  gap: 4px;
}

.total-label {
  font-size: 14px;
  color: var(--text-regular);
}

.total-price {
  font-size: 24px;
  font-weight: 700;
  color: #f56c6c;
}

@media screen and (max-width: 768px) {
  .cart-bottom {
    padding: 10px 16px;
  }

  .total-price {
    font-size: 20px;
  }

  .cart-item {
    flex-wrap: wrap;
    gap: 10px;
  }
}
</style>
