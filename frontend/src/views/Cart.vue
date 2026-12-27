<template>
  <div class="page cart-page">
    <h1 class="page-title serif">{{ t('cart.title') }}</h1>
    <p class="page-sub">{{ t('cart.sub') }}</p>

    <div v-loading="loading" class="cart-layout">
      <div class="cart-list card" v-if="items.length">
        <div class="list-head">
          <el-checkbox :model-value="allChecked" :indeterminate="indeterminate" @change="toggleAll">{{ t('cart.selectAll') }}</el-checkbox>
          <span>{{ t('cart.count', { total: items.length, selected: selectedIds.length }) }}</span>
        </div>
        <div v-for="item in items" :key="item.cartId" :class="['cart-item', { disabled: !item.available }]">
          <el-checkbox :model-value="selectedIds.includes(item.bookId)" :disabled="!item.available"
            @change="(v) => toggleItem(item, v)" />
          <div class="cover" @click="openBook(item.bookId)">
            <img v-if="item.book?.coverImage" :src="item.book.coverImage" :alt="item.book.title" />
            <div v-else class="cover-fallback">{{ item.book?.title }}</div>
          </div>
          <div class="info" @click="openBook(item.bookId)">
            <h3 class="line-1">{{ item.book?.title || t('cart.bookDeleted') }}</h3>
            <p class="muted">{{ item.book?.author }} · {{ item.book?.publisher }}</p>
            <div class="tags">
              <span class="condition-tag">{{ t('common.conditionNew', { level: item.book?.conditionLevel }) }}</span>
              <el-tag v-if="!item.available" type="info" size="small">{{ item.unavailableReason }}</el-tag>
              <el-tag v-else type="success" size="small" effect="plain">{{ t('cart.available') }}</el-tag>
            </div>
          </div>
          <div class="right">
            <span class="price"><small>¥</small>{{ Number(item.book?.price || 0).toFixed(2) }}</span>
            <el-button text type="danger" size="small" @click="remove(item)">{{ t('cart.remove') }}</el-button>
          </div>
        </div>
      </div>

      <el-empty v-else-if="!loading" :description="t('cart.empty')">
        <el-button type="primary" @click="$router.push('/books')">{{ t('cart.goMarket') }}</el-button>
      </el-empty>

      <aside class="summary card" v-if="items.length">
        <h3>{{ t('cart.summaryTitle') }}</h3>
        <div class="summary-row"><span>{{ t('cart.selectedBooks') }}</span><strong>{{ t('cart.bookCount', { count: selectedItems.length }) }}</strong></div>
        <div class="summary-row"><span>{{ t('cart.amount') }}</span><strong>¥{{ totalAmount.toFixed(2) }}</strong></div>
        <div class="summary-row muted-row">
          <span>{{ t('cart.tradeMethod') }}</span>
          <span>{{ currentAddress ? t('cart.delivery') : t('cart.inPerson') }}</span>
        </div>
        <el-button type="primary" size="large" class="checkout" :disabled="!selectedItems.length" @click="openCheckout">
          {{ t('cart.checkout', { count: selectedIds.length }) }}
        </el-button>
        <p class="summary-tip">{{ t('cart.summaryTip') }}</p>
      </aside>
    </div>

    <el-dialog v-model="checkoutVisible" :title="t('cart.dialogTitle')" width="520px">
      <div class="checkout-books">
        <div v-for="item in selectedItems" :key="item.bookId" class="checkout-book">
          <span class="line-1">{{ item.book?.title }}</span>
          <strong>¥{{ Number(item.book?.price || 0).toFixed(2) }}</strong>
        </div>
      </div>
      <el-form label-position="top">
        <el-form-item :label="t('cart.addressLabel')">
          <el-select v-model="addressId" :placeholder="t('cart.addressPlaceholder')" style="width: 100%" clearable>
            <el-option v-for="a in addresses" :key="a.id" :value="a.id"
              :label="`${a.receiver} ${a.phone} ${a.region}${a.detail}`">
              <span>{{ a.receiver }} {{ a.phone }}</span>
              <span class="option-sub">{{ a.region }}{{ a.detail }}</span>
            </el-option>
          </el-select>
        </el-form-item>
        <div v-if="currentAddress" class="address-preview">
          <el-icon><Location /></el-icon>
          <div>
            <strong>{{ currentAddress.receiver }} {{ currentAddress.phone }}</strong>
            <p>{{ currentAddress.region }} {{ currentAddress.detail }}</p>
          </div>
          <el-tag v-if="currentAddress.isDefault === 1" size="small" type="success" effect="plain">{{ t('cart.defaultTag') }}</el-tag>
        </div>
        <el-alert v-else-if="!addresses.length" type="warning" :closable="false" show-icon class="no-address">
          <template #title>
            {{ t('cart.noAddressBefore') }}
            <el-link type="primary" :underline="false" @click="goAddresses">{{ t('cart.addAddress') }}</el-link>
            {{ t('cart.noAddressAfter') }}
          </template>
        </el-alert>
        <el-form-item :label="t('cart.remarkLabel')">
          <el-input v-model="remark" type="textarea" :rows="2" maxlength="200" :placeholder="t('cart.remarkPlaceholder')" />
        </el-form-item>
      </el-form>
      <div class="checkout-total">{{ t('cart.total') }}<strong>¥{{ totalAmount.toFixed(2) }}</strong></div>
      <template #footer>
        <el-button @click="checkoutVisible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="submitting" @click="checkout">{{ t('cart.submitOrder') }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '@/api'

const router = useRouter()
const { t } = useI18n()
const items = ref([])
const selectedIds = ref([])
const loading = ref(false)
const checkoutVisible = ref(false)
const submitting = ref(false)
const addresses = ref([])
const addressId = ref(null)
const remark = ref('')

const selectedItems = computed(() => items.value.filter((i) => selectedIds.value.includes(i.bookId)))
const totalAmount = computed(() => selectedItems.value.reduce((sum, i) => sum + Number(i.book?.price || 0), 0))
const currentAddress = computed(() => addresses.value.find((a) => a.id === addressId.value) || null)
const availableItems = computed(() => items.value.filter((i) => i.available))
const allChecked = computed(() => availableItems.value.length > 0 && selectedIds.value.length === availableItems.value.length)
const indeterminate = computed(() => selectedIds.value.length > 0 && selectedIds.value.length < availableItems.value.length)

async function loadAddresses() {
  try {
    const prev = addressId.value
    addresses.value = await api.addresses()
    if (prev && addresses.value.some((a) => a.id === prev)) {
      addressId.value = prev
      return
    }
    const def = addresses.value.find((a) => a.isDefault === 1) || addresses.value[0]
    addressId.value = def ? def.id : null
  } catch (e) {
    addresses.value = []
  }
}

async function load() {
  loading.value = true
  try {
    items.value = await api.cart()
    selectedIds.value = items.value.filter((i) => i.available && i.selected === 1).map((i) => i.bookId)
  } finally {
    loading.value = false
  }
}

function toggleAll(value) {
  selectedIds.value = value ? availableItems.value.map((i) => i.bookId) : []
}

function toggleItem(item, value) {
  if (value) {
    if (!selectedIds.value.includes(item.bookId)) selectedIds.value.push(item.bookId)
  } else {
    selectedIds.value = selectedIds.value.filter((id) => id !== item.bookId)
  }
}

function openBook(id) {
  router.push(`/book/${id}`)
}

async function remove(item) {
  await api.removeCart(item.bookId)
  ElMessage.success(t('cart.removed'))
  load()
}

async function openCheckout() {
  remark.value = ''
  await loadAddresses()
  checkoutVisible.value = true
}

function goAddresses() {
  router.push('/addresses')
}

async function checkout() {
  submitting.value = true
  try {
    const orders = await api.createOrders({
      bookIds: selectedIds.value,
      remark: remark.value,
      addressId: addressId.value || null
    })
    checkoutVisible.value = false
    await ElMessageBox.alert(
      t('cart.orderCreated', { count: orders.length }) + (addressId.value ? '' : t('cart.orderCreatedInPerson')),
      t('cart.orderSuccessTitle'),
      { confirmButtonText: t('cart.goPay'), type: 'success' }
    )
    router.push({ path: '/orders', query: { view: 'buyer', status: 'pending' } })
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  load()
  loadAddresses()
})
</script>

<style scoped>
.cart-layout {
  display: flex;
  gap: 22px;
  align-items: flex-start;
}

.cart-list {
  flex: 1;
  padding: 8px 22px 22px;
  min-width: 0;
}

.list-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 14px 0;
  border-bottom: 1px solid var(--line);
  font-size: 13px;
  color: var(--muted);
}

.cart-item {
  display: flex;
  gap: 16px;
  align-items: center;
  padding: 18px 0;
  border-bottom: 1px dashed var(--line);
}

.cart-item.disabled {
  opacity: 0.65;
}

.cover {
  width: 78px;
  height: 104px;
  border-radius: 8px;
  overflow: hidden;
  background: #eee9de;
  cursor: pointer;
  flex-shrink: 0;
}

.cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.cover-fallback {
  height: 100%;
  display: grid;
  place-items: center;
  background: linear-gradient(160deg, #2f6b5e, #6b9a8c);
  color: #fff;
  font-size: 12px;
  padding: 8px;
  text-align: center;
}

.info {
  flex: 1;
  min-width: 0;
  cursor: pointer;
}

.info h3 {
  font-size: 15px;
  margin-bottom: 6px;
}

.info p {
  font-size: 12px;
  margin: 0 0 8px;
}

.tags {
  display: flex;
  gap: 8px;
  align-items: center;
}

.right {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 6px;
}

.price {
  font-size: 20px;
}

.summary {
  width: 300px;
  flex-shrink: 0;
  padding: 22px;
  position: sticky;
  top: 92px;
}

.summary h3 {
  font-size: 16px;
  margin-bottom: 16px;
}

.summary-row {
  display: flex;
  justify-content: space-between;
  font-size: 13px;
  color: #4a5a63;
  margin-bottom: 10px;
}

.summary-row strong {
  font-size: 15px;
}

.muted-row {
  color: var(--muted);
  padding-bottom: 12px;
  border-bottom: 1px dashed var(--line);
}

.checkout {
  width: 100%;
  margin-top: 18px;
  height: 46px;
}

.summary-tip {
  font-size: 11px;
  color: #9aa7ae;
  line-height: 1.7;
  margin: 12px 0 0;
}

.checkout-books {
  background: #faf8f2;
  border-radius: 10px;
  padding: 10px 14px;
  margin-bottom: 14px;
  max-height: 160px;
  overflow: auto;
}

.checkout-book {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  font-size: 13px;
  padding: 5px 0;
}

.checkout-total {
  text-align: right;
  font-size: 14px;
}

.option-sub {
  float: right;
  color: var(--muted);
  font-size: 12px;
  margin-left: 12px;
}

.address-preview {
  display: flex;
  align-items: center;
  gap: 10px;
  background: #faf8f2;
  border: 1px solid var(--line);
  border-radius: 10px;
  padding: 10px 14px;
  margin-bottom: 16px;
  color: var(--brand);
}

.address-preview div {
  flex: 1;
  min-width: 0;
}

.address-preview strong {
  font-size: 13px;
  color: var(--ink);
}

.address-preview p {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--muted);
}

.no-address {
  margin-bottom: 16px;
  border-radius: 10px;
}

.checkout-total strong {
  color: var(--danger);
  font-size: 20px;
}

@media (max-width: 900px) {
  .cart-layout {
    flex-direction: column;
  }
  .summary {
    width: 100%;
    position: static;
  }
}
</style>
