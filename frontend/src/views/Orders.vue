<template>
  <div class="page orders-page">
    <h1 class="page-title serif">{{ t('orders.title') }}</h1>
    <p class="page-sub">{{ t('orders.sub') }}</p>

    <div class="orders-toolbar">
      <el-radio-group v-model="view" @change="switchView">
        <el-radio-button value="buyer">{{ t('orders.tabBought') }}</el-radio-button>
        <el-radio-button value="seller">{{ t('orders.tabSold') }}</el-radio-button>
        <el-radio-button value="afterSales">{{ t('orders.tabAfterSales') }}</el-radio-button>
      </el-radio-group>
      <div class="status-chips">
        <button v-for="s in statusOptions" :key="s.value" :class="{ active: status === s.value }" @click="changeStatus(s.value)">
          {{ s.label }}
        </button>
      </div>
    </div>

    <template v-if="view === 'afterSales'">
      <div class="as-side">
        <el-radio-group v-model="asSide" size="small" @change="changeAsSide">
          <el-radio-button value="buyer">{{ t('orders.tabApplied') }}</el-radio-button>
          <el-radio-button value="seller">{{ t('orders.tabReceived') }}</el-radio-button>
        </el-radio-group>
        <span class="muted">{{ t('orders.asIntro') }}</span>
      </div>

      <div v-loading="asLoading" class="order-list">
        <div v-for="item in afterSales" :key="item.id" class="order-card card">
          <div class="order-head">
            <div class="head-left">
              <span class="order-no">{{ t('orders.afterSale.no', { no: item.afterSaleNo }) }}</span>
              <span class="time">{{ t('orders.orderNo', { no: item.orderNo }) }}</span>
              <span class="time">{{ formatTime(item.appliedAt) }}</span>
            </div>
            <div class="head-tags">
              <el-tag size="small" effect="plain">{{ asTypeText(item.type) }}</el-tag>
              <el-tag :type="asStatusType(item.status)" effect="light">{{ asStatusText(item.status) }}</el-tag>
            </div>
          </div>
          <div class="as-body">
            <div class="as-main">
              <h3 class="line-1">{{ item.bookTitle }}</h3>
              <p class="muted">
                {{ t('orders.buyerLabel') }}：{{ item.buyerName || '—' }} · {{ t('orders.sellerLabel') }}：{{ item.sellerName || '—' }}
              </p>
              <p class="muted">{{ t('orders.reasonLabel') }}{{ asReasonText(item.reasonCode) }}</p>
              <p class="as-desc" v-if="item.description">{{ item.description }}</p>
            </div>
            <div class="amount">
              <span class="price"><small>¥</small>{{ Number(item.amount).toFixed(2) }}</span>
              <span class="qty">{{ t('orders.asAmount') }}</span>
            </div>
          </div>
          <div class="order-foot">
            <div class="actions">
              <template v-if="isAsBuyer(item)">
                <el-button v-if="item.status === 'returning'" type="primary" size="small" @click="openReturn(item)">{{ t('orders.fillReturn') }}</el-button>
                <el-button v-if="['applied', 'seller_rejected', 'returning', 'returned'].includes(item.status)" size="small"
                  type="warning" plain @click="escalate(item)">{{ t('orders.escalate') }}</el-button>
                <el-button v-if="['applied', 'seller_rejected'].includes(item.status)" size="small" @click="cancelAs(item)">{{ t('orders.cancelAs') }}</el-button>
              </template>
              <template v-else>
                <el-button v-if="item.status === 'applied'" type="primary" size="small" @click="handleAs(item, 'approve')">{{ t('orders.approveAs') }}</el-button>
                <el-button v-if="item.status === 'applied'" size="small" @click="handleAs(item, 'reject')">{{ t('orders.rejectAs') }}</el-button>
                <el-button v-if="item.status === 'returned'" type="primary" size="small" @click="handleAs(item, 'confirm_return')">{{ t('orders.confirmReturn') }}</el-button>
                <span v-if="['returning', 'arbitrating'].includes(item.status)" class="hint">
                  {{ item.status === 'returning' ? t('orders.waitingReturn') : t('orders.waitingArbitration') }}
                </span>
              </template>
              <el-button text size="small" @click="openAsDetail(item)">{{ t('orders.viewDetail') }}</el-button>
            </div>
          </div>
        </div>
      </div>

      <el-empty v-if="!asLoading && !afterSales.length" :description="t('orders.asEmpty')" />

      <div class="pager" v-if="asTotal > size">
        <el-pagination background layout="prev, pager, next" :total="asTotal" :page-size="size"
          :current-page="asPage" @current-change="changeAsPage" />
      </div>
    </template>

    <template v-else>
      <div v-loading="loading" class="order-list">
        <div v-for="order in orders" :key="order.id" class="order-card card">
          <div class="order-head">
            <div class="head-left">
              <span class="order-no">{{ t('orders.orderNo', { no: order.orderNo }) }}</span>
              <span class="time">{{ formatTime(order.createdAt) }}</span>
              <span v-if="order.payDeadline && order.status === 'pending'" class="deadline">
                {{ t('orders.payDeadline', { time: formatTime(order.payDeadline) }) }}
              </span>
              <span v-else-if="order.payDeadline" class="time">
                {{ t('orders.payDeadline', { time: formatTime(order.payDeadline) }) }}
              </span>
            </div>
            <div class="head-tags">
              <el-tag v-if="order.afterSaleStatus" size="small" type="warning" effect="plain">
                {{ t('orders.afterSaleTag', { status: asStatusText(order.afterSaleStatus) }) }}
              </el-tag>
              <el-tag :type="statusType(order.status)" effect="light">{{ statusText(order.status) }}</el-tag>
            </div>
          </div>

          <div class="order-body">
            <div class="cover" @click="$router.push(`/book/${order.bookId}`)">
              <img v-if="order.coverImage" :src="order.coverImage" :alt="order.bookTitle" />
              <div v-else class="cover-fallback">{{ order.bookTitle }}</div>
            </div>
            <div class="main">
              <h3 class="line-1" @click="$router.push(`/book/${order.bookId}`)">{{ order.bookTitle }}</h3>
              <p class="muted">
                {{ view === 'buyer' ? t('orders.sellerLabel') : t('orders.buyerLabel') }}：{{ view === 'buyer' ? order.sellerName : order.buyerName }}
                <span v-if="view === 'buyer' && order.sellerPhoneMasked"> · {{ order.sellerPhoneMasked }}</span>
                <span v-if="view === 'seller' && order.buyerPhoneMasked"> · {{ order.buyerPhoneMasked }}</span>
              </p>
              <p class="remark" v-if="order.remark">{{ t('orders.remarkLabel') }}{{ order.remark }}</p>
              <div class="steps">
                <span v-for="(step, i) in stepsOf(order.status)" :key="i" :class="['step', { done: step.done }]">{{ step.label }}</span>
              </div>
            </div>
            <div class="amount">
              <span class="price"><small>¥</small>{{ Number(order.amount).toFixed(2) }}</span>
              <span class="qty">{{ t('orders.oneItem') }}</span>
            </div>
          </div>

          <div class="address-line">
            <el-icon><Location /></el-icon>
            <template v-if="order.receiverName">
              <span>{{ order.receiverName }} {{ order.receiverPhone }}</span>
              <span class="muted">{{ order.receiverRegion }} {{ order.receiverDetail }}</span>
            </template>
            <span v-else class="muted">{{ t('orders.inPersonNoAddress') }}</span>
          </div>

          <div class="order-foot">
            <div class="cancel-reason" v-if="order.cancelReason">{{ t('orders.cancelReason') }}{{ order.cancelReason }}</div>
            <div class="actions" v-else>
              <template v-if="view === 'buyer'">
                <el-button v-if="order.status === 'pending'" type="primary" size="small" :loading="paying" @click="openPay(order)">{{ t('orders.pay') }}</el-button>
                <el-button v-if="order.status === 'pending'" size="small" @click="cancel(order)">{{ t('orders.cancelOrder') }}</el-button>
                <el-button v-if="order.status === 'shipped'" type="primary" size="small" @click="receive(order)">{{ t('orders.confirmReceipt') }}</el-button>
                <el-button v-if="order.status === 'shipped'" size="small" @click="openTracking(order)">{{ t('orders.viewLogistics') }}</el-button>
                <el-button v-if="order.status === 'received'" type="primary" size="small" @click="complete(order)">{{ t('orders.complete') }}</el-button>
                <el-button v-if="['paid', 'shipped', 'received', 'completed'].includes(order.status)" size="small"
                  :disabled="hasActiveAfterSale(order)" @click="openAfterSale(order)">{{ t('orders.requestAfterSale') }}</el-button>
                <el-button v-if="canReview(order, 'buyer')" size="small" @click="openReview(order, 'buyer')">{{ t('orders.reviewSeller') }}</el-button>
                <span v-if="order.status === 'paid'" class="hint">{{ t('orders.waitingShip') }}</span>
                <span v-if="order.status === 'shipped' && order.buyerReviewed === false" class="hint">{{ t('orders.confirmBeforeReview') }}</span>
              </template>
              <template v-else>
                <el-button v-if="order.status === 'paid'" type="primary" size="small" @click="openShip(order)">{{ t('orders.confirmShip') }}</el-button>
                <el-button v-if="order.status === 'shipped'" size="small" @click="openTracking(order)">{{ t('orders.viewLogistics') }}</el-button>
                <el-button v-if="canReview(order, 'seller')" size="small" @click="openReview(order, 'seller')">{{ t('orders.reviewBuyer') }}</el-button>
                <span v-if="order.status === 'pending'" class="hint">{{ t('orders.waitingPay') }}</span>
                <span v-if="order.status === 'shipped'" class="hint">{{ t('orders.waitingReceipt') }}</span>
              </template>
              <el-button text size="small" @click="showDetail(order)">{{ t('orders.orderDetail') }}</el-button>
            </div>
          </div>
        </div>
      </div>

      <el-empty v-if="!loading && !orders.length" :description="t('orders.emptyOrders')">
        <el-button type="primary" plain @click="$router.push('/books')">{{ t('orders.goMarket') }}</el-button>
      </el-empty>

      <div class="pager" v-if="total > size">
        <el-pagination background layout="prev, pager, next" :total="total" :page-size="size"
          :current-page="page" @current-change="changePage" />
      </div>
    </template>

    <!-- Mock 收银台 -->
    <el-dialog v-model="payVisible" :title="t('orders.cashier.title')" width="440px" @closed="stopCountdown">
      <div class="cashier" v-if="payment">
        <p class="cashier-tip">{{ t('orders.cashier.tip') }}</p>
        <div class="cashier-amount"><small>¥</small>{{ Number(payment.amount || 0).toFixed(2) }}</div>
        <el-descriptions :column="1" border size="small">
          <el-descriptions-item :label="t('orders.cashier.payNo')">{{ payment.paymentNo }}</el-descriptions-item>
          <el-descriptions-item :label="t('orders.cashier.channel')">{{ t('orders.cashier.mockChannel') }}</el-descriptions-item>
          <el-descriptions-item :label="t('orders.cashier.payStatus')">{{ payment.status === 'success' ? t('orders.cashier.paid') : t('orders.cashier.unpaid') }}</el-descriptions-item>
          <el-descriptions-item :label="t('orders.cashier.remaining')">
            <span class="countdown">{{ remainText }}</span>
          </el-descriptions-item>
        </el-descriptions>
        <p class="cashier-url" v-if="payment.payUrl">{{ t('orders.cashier.url', { url: payment.payUrl }) }}</p>
        <p class="cashier-note">{{ t('orders.cashier.note') }}</p>
      </div>
      <template #footer>
        <el-button @click="payVisible = false">{{ t('common.close') }}</el-button>
        <el-button type="primary" :loading="mockPaying" :disabled="!payment || payment.status === 'success'"
          @click="doMockPay">{{ t('orders.cashier.mockPay') }}</el-button>
      </template>
    </el-dialog>

    <!-- 发货 -->
    <el-dialog v-model="shipVisible" :title="t('orders.ship.title')" width="420px">
      <el-form label-width="90px">
        <el-form-item :label="t('orders.carrier')">
          <el-select v-model="shipForm.carrierCode" style="width: 100%">
            <el-option v-for="c in carriers" :key="c.value" :label="c.label" :value="c.value" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('orders.trackingNo')">
          <el-input v-model="shipForm.trackingNo" maxlength="64" :placeholder="t('orders.ship.trackingPlaceholder')" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="shipVisible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="shipping" @click="submitShip">{{ t('orders.confirmShip') }}</el-button>
      </template>
    </el-dialog>

    <!-- 物流轨迹 -->
    <el-dialog v-model="trackingVisible" :title="t('orders.tracking.title')" width="520px">
      <div v-loading="trackingLoading">
        <el-descriptions :column="2" border size="small" v-if="tracking">
          <el-descriptions-item :label="t('orders.carrier')">{{ tracking.carrierName }}</el-descriptions-item>
          <el-descriptions-item :label="t('orders.trackingNo')">{{ tracking.trackingNo }}</el-descriptions-item>
          <el-descriptions-item :label="t('orders.tracking.shipTime')">{{ formatTime(tracking.shippedAt) }}</el-descriptions-item>
          <el-descriptions-item :label="t('orders.tracking.deliveredTime')">{{ formatTime(tracking.deliveredAt) || '—' }}</el-descriptions-item>
        </el-descriptions>
        <el-timeline v-if="tracking?.tracks?.length" class="track-line">
          <el-timeline-item v-for="t in tracking.tracks" :key="t.id" :timestamp="formatTime(t.occurredAt)" placement="top">
            <div class="track-item">
              <strong>{{ trackText(t.status) }}</strong>
              <p>{{ t.description }}<span v-if="t.location" class="muted"> · {{ t.location }}</span></p>
            </div>
          </el-timeline-item>
        </el-timeline>
        <el-empty v-else-if="!trackingLoading" :description="t('orders.tracking.empty')" :image-size="70" />
      </div>
    </el-dialog>

    <!-- 申请售后 -->
    <el-dialog v-model="afterSaleVisible" :title="t('orders.afterSale.applyTitle')" width="540px">
      <el-form label-width="90px">
        <el-form-item :label="t('orders.afterSale.typeLabel')">
          <el-radio-group v-model="asForm.type">
            <el-radio value="refund_only">{{ t('orders.afterSale.type.refundOnly') }}</el-radio>
            <el-radio value="return_refund">{{ t('orders.afterSale.type.returnRefund') }}</el-radio>
            <el-radio value="dispute">{{ t('orders.afterSale.type.dispute') }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item :label="t('orders.afterSale.reasonLabel')">
          <el-select v-model="asForm.reasonCode" style="width: 100%">
            <el-option v-for="r in asReasons" :key="r.value" :label="r.label" :value="r.value" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('orders.afterSale.amountLabel')">
          <el-input-number v-model="asForm.amount" :min="0.01" :max="asForm.maxAmount" :precision="2" :step="1"
            style="width: 180px" />
          <span class="muted small">{{ t('orders.afterSale.maxRefund', { amount: Number(asForm.maxAmount || 0).toFixed(2) }) }}</span>
        </el-form-item>
        <el-form-item :label="t('orders.afterSale.descLabel')">
          <el-input v-model="asForm.description" type="textarea" :rows="3" maxlength="1000" show-word-limit
            :placeholder="t('orders.afterSale.descPlaceholder')" />
        </el-form-item>
        <el-form-item :label="t('orders.afterSale.evidenceLabel')">
          <div class="evidence-upload">
            <div v-for="(img, i) in asForm.images" :key="img" class="evidence-item">
              <img :src="img" :alt="t('orders.afterSale.evidenceAlt')" />
              <el-icon class="remove" @click="asForm.images.splice(i, 1)"><CircleCloseFilled /></el-icon>
            </div>
            <el-upload v-if="asForm.images.length < 3" :show-file-list="false" :http-request="uploadEvidence"
              accept="image/*" class="evidence-add">
              <div class="add-box"><el-icon><Plus /></el-icon><span>{{ t('orders.afterSale.uploadEvidence') }}</span></div>
            </el-upload>
          </div>
          <p class="muted small">{{ t('orders.afterSale.evidenceTip') }}</p>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="afterSaleVisible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="asSubmitting" @click="submitAfterSale">{{ t('orders.afterSale.submit') }}</el-button>
      </template>
    </el-dialog>

    <!-- 售后详情 -->
    <el-dialog v-model="asDetailVisible" :title="t('orders.afterSale.detailTitle')" width="600px">
      <div v-loading="asDetailLoading" v-if="asDetail">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item :label="t('orders.afterSale.noLabel')">{{ asDetail.afterSaleNo }}</el-descriptions-item>
          <el-descriptions-item :label="t('orders.orderNoLabel')">{{ asDetail.orderNo }}</el-descriptions-item>
          <el-descriptions-item :label="t('orders.book')">{{ asDetail.bookTitle }}</el-descriptions-item>
          <el-descriptions-item :label="t('orders.type')">{{ asTypeText(asDetail.type) }}</el-descriptions-item>
          <el-descriptions-item :label="t('orders.reason')">{{ asReasonText(asDetail.reasonCode) }}</el-descriptions-item>
          <el-descriptions-item :label="t('orders.amount')">¥{{ Number(asDetail.amount).toFixed(2) }}</el-descriptions-item>
          <el-descriptions-item :label="t('common.status')">
            <el-tag :type="asStatusType(asDetail.status)" size="small">{{ asStatusText(asDetail.status) }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item :label="t('orders.afterSale.appliedAt')">{{ formatTime(asDetail.appliedAt) }}</el-descriptions-item>
          <el-descriptions-item :label="t('orders.afterSale.descLabel')" :span="2">{{ asDetail.description || '—' }}</el-descriptions-item>
          <el-descriptions-item :label="t('orders.afterSale.sellerReply')" :span="2">{{ asDetail.sellerReply || '—' }}</el-descriptions-item>
          <el-descriptions-item :label="t('orders.afterSale.returnLogistics')" :span="2">
            {{ asDetail.returnCarrier ? `${asDetail.returnCarrier} ${asDetail.returnTrackingNo}` : '—' }}
          </el-descriptions-item>
          <el-descriptions-item :label="t('orders.afterSale.arbitrateNote')" :span="2" v-if="asDetail.arbitrateNote">
            {{ asDetail.arbitrateNote }}
          </el-descriptions-item>
        </el-descriptions>

        <div class="as-images" v-if="asDetail.images?.length">
          <img v-for="img in asDetail.images" :key="img" :src="img" :alt="t('orders.afterSale.evidenceAlt')" />
        </div>

        <div class="as-timeline">
          <h4>{{ t('orders.afterSale.timeline') }}</h4>
          <el-timeline v-if="asDetail.events?.length">
            <el-timeline-item v-for="e in asDetail.events" :key="e.id" :timestamp="formatTime(e.createdAt)" placement="top">
              <div class="track-item">
                <strong>{{ actorText(e.actorRole) }} · {{ asEventText(e.action) }}</strong>
                <p>{{ e.content || '—' }}</p>
              </div>
            </el-timeline-item>
          </el-timeline>
          <el-empty v-else :description="t('orders.afterSale.noEvents')" :image-size="60" />
        </div>

        <div class="as-ops" v-if="asDetail.status !== 'closed'">
          <el-input v-model="asReply" size="small" maxlength="500" :placeholder="t('orders.afterSale.replyPlaceholder')" />
          <el-button size="small" @click="addEvidence">{{ t('orders.afterSale.addNote') }}</el-button>
          <template v-if="asDetail.sellerId === uid">
            <el-button v-if="asDetail.status === 'applied'" size="small" type="primary" @click="handleAs(asDetail, 'approve')">{{ t('orders.approve') }}</el-button>
            <el-button v-if="asDetail.status === 'applied'" size="small" @click="handleAs(asDetail, 'reject')">{{ t('orders.reject') }}</el-button>
            <el-button v-if="asDetail.status === 'returned'" size="small" type="primary" @click="handleAs(asDetail, 'confirm_return')">{{ t('orders.confirmRefund') }}</el-button>
          </template>
          <template v-else>
            <el-button v-if="asDetail.status === 'returning'" size="small" type="primary" @click="openReturn(asDetail)">{{ t('orders.fillReturnLogistics') }}</el-button>
            <el-button v-if="['applied', 'seller_rejected', 'returning', 'returned'].includes(asDetail.status)" size="small"
              type="warning" plain @click="escalate(asDetail)">{{ t('orders.platformIntervene') }}</el-button>
            <el-button v-if="['applied', 'seller_rejected'].includes(asDetail.status)" size="small" @click="cancelAs(asDetail)">{{ t('orders.withdraw') }}</el-button>
          </template>
        </div>
      </div>
    </el-dialog>

    <!-- 退货运单 -->
    <el-dialog v-model="returnVisible" :title="t('orders.return.title')" width="400px">
      <el-form label-width="90px">
        <el-form-item :label="t('orders.carrier')">
          <el-select v-model="returnForm.carrierCode" style="width: 100%">
            <el-option v-for="c in carriers" :key="c.value" :label="c.label" :value="c.value" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('orders.return.trackingNo')">
          <el-input v-model="returnForm.trackingNo" maxlength="64" :placeholder="t('orders.return.trackingPlaceholder')" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="returnVisible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="returning" @click="submitReturn">{{ t('common.submit') }}</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="reviewVisible" :title="t('orders.review.title')" width="420px">
      <div class="review-target">{{ reviewTarget }}</div>
      <el-rate v-model="reviewForm.rating" :texts="reviewTexts" show-text />
      <el-input v-model="reviewForm.content" type="textarea" :rows="3" maxlength="500" show-word-limit
        :placeholder="t('orders.review.placeholder')" class="review-input" />
      <template #footer>
        <el-button @click="reviewVisible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="submitting" @click="submitReview">{{ t('orders.review.submit') }}</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="detailVisible" :title="t('orders.detail.title')" width="520px">
      <el-descriptions :column="1" border v-if="currentOrder">
        <el-descriptions-item :label="t('orders.orderNoLabel')">{{ currentOrder.orderNo }}</el-descriptions-item>
        <el-descriptions-item :label="t('orders.book')">{{ currentOrder.bookTitle }}</el-descriptions-item>
        <el-descriptions-item :label="t('orders.amount')">¥{{ Number(currentOrder.amount).toFixed(2) }}</el-descriptions-item>
        <el-descriptions-item :label="t('common.status')">{{ statusText(currentOrder.status) }}</el-descriptions-item>
        <el-descriptions-item :label="t('orders.buyerLabel')">{{ currentOrder.buyerName }}</el-descriptions-item>
        <el-descriptions-item :label="t('orders.sellerLabel')">{{ currentOrder.sellerName }}</el-descriptions-item>
        <el-descriptions-item :label="t('orders.detail.receiverInfo')">
          {{ currentOrder.receiverName
            ? `${currentOrder.receiverName} ${currentOrder.receiverPhone} ${currentOrder.receiverRegion} ${currentOrder.receiverDetail}`
            : t('orders.detail.inPerson') }}
        </el-descriptions-item>
        <el-descriptions-item :label="t('orders.detail.payDeadline')">{{ formatTime(currentOrder.payDeadline) || '—' }}</el-descriptions-item>
        <el-descriptions-item :label="t('orders.detail.createdAt')">{{ formatTime(currentOrder.createdAt) }}</el-descriptions-item>
        <el-descriptions-item :label="t('orders.detail.payTime')">{{ formatTime(currentOrder.payTime) || '—' }}</el-descriptions-item>
        <el-descriptions-item :label="t('orders.detail.shipTime')">{{ formatTime(currentOrder.shipTime) || '—' }}</el-descriptions-item>
        <el-descriptions-item :label="t('orders.detail.receiveTime')">{{ formatTime(currentOrder.receiveTime) || '—' }}</el-descriptions-item>
        <el-descriptions-item :label="t('orders.detail.remark')">{{ currentOrder.remark || '—' }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '@/api'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const { t } = useI18n()
const store = useUserStore()
const uid = computed(() => store.user?.id)

const initialView = ['buyer', 'seller', 'afterSales'].includes(route.query.view) ? route.query.view : 'buyer'
const view = ref(initialView)
const asSide = ref('buyer')
const status = ref(route.query.status || 'all')
const orders = ref([])
const total = ref(0)
const page = ref(1)
const size = 6
const loading = ref(false)
const reviewVisible = ref(false)
const detailVisible = ref(false)
const submitting = ref(false)
const currentOrder = ref(null)
const reviewTarget = ref('')
const reviewForm = reactive({ orderId: null, rating: 5, content: '' })

const afterSales = ref([])
const asTotal = ref(0)
const asPage = ref(1)
const asLoading = ref(false)

const carriers = computed(() => [
  { label: t('orders.carriers.mock'), value: 'mock' },
  { label: t('orders.carriers.sf'), value: 'sf' },
  { label: t('orders.carriers.yt'), value: 'yt' },
  { label: t('orders.carriers.jd'), value: 'jd' },
  { label: t('orders.carriers.zto'), value: 'zto' }
])

const asReasons = computed(() => [
  { label: t('orders.afterSale.reason.notReceived'), value: 'not_received' },
  { label: t('orders.afterSale.reason.damaged'), value: 'damaged' },
  { label: t('orders.afterSale.reason.mismatch'), value: 'description_mismatch' },
  { label: t('orders.afterSale.reason.other'), value: 'other' }
])

const statuses = computed(() => [
  { label: t('common.all'), value: 'all' },
  { label: t('orders.status.pending'), value: 'pending' },
  { label: t('orders.status.paid'), value: 'paid' },
  { label: t('orders.status.shipped'), value: 'shipped' },
  { label: t('orders.status.received'), value: 'received' },
  { label: t('orders.status.completed'), value: 'completed' },
  { label: t('orders.status.cancelled'), value: 'cancelled' }
])

const asStatuses = computed(() => [
  { label: t('common.all'), value: 'all' },
  { label: t('orders.afterSale.status.applied'), value: 'applied' },
  { label: t('orders.afterSale.status.sellerRejected'), value: 'seller_rejected' },
  { label: t('orders.afterSale.status.returning'), value: 'returning' },
  { label: t('orders.afterSale.status.returned'), value: 'returned' },
  { label: t('orders.afterSale.status.arbitrating'), value: 'arbitrating' },
  { label: t('orders.afterSale.status.refunded'), value: 'refunded' },
  { label: t('orders.afterSale.status.arbitrated'), value: 'arbitrated' },
  { label: t('orders.afterSale.status.closed'), value: 'closed' }
])

const statusOptions = computed(() => (view.value === 'afterSales' ? asStatuses.value : statuses.value))

const reviewTexts = computed(() => [
  t('orders.review.rate1'),
  t('orders.review.rate2'),
  t('orders.review.rate3'),
  t('orders.review.rate4'),
  t('orders.review.rate5')
])

function statusText(s) {
  return statuses.value.find((x) => x.value === s)?.label || s
}

function statusType(s) {
  return { pending: 'warning', paid: 'primary', shipped: 'primary', received: 'success', completed: 'success', cancelled: 'info' }[s] || 'info'
}

function asStatusText(s) {
  return asStatuses.value.find((x) => x.value === s)?.label || s
}

function asStatusType(s) {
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

function asTypeText(s) {
  const map = {
    refund_only: t('orders.afterSale.type.refundOnly'),
    return_refund: t('orders.afterSale.type.returnRefund'),
    dispute: t('orders.afterSale.type.dispute')
  }
  return map[s] || s
}

function asReasonText(s) {
  return asReasons.value.find((x) => x.value === s)?.label || s
}

function actorText(role) {
  const map = {
    buyer: t('orders.buyerLabel'),
    seller: t('orders.sellerLabel'),
    admin: t('orders.afterSale.actor.platform'),
    system: t('orders.afterSale.actor.system')
  }
  return map[role] || role
}

function asEventText(action) {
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

function trackText(s) {
  const map = {
    created: t('orders.tracking.status.created'),
    picked_up: t('orders.tracking.status.pickedUp'),
    in_transit: t('orders.tracking.status.inTransit'),
    delivered: t('orders.tracking.status.delivered'),
    exception: t('orders.tracking.status.exception')
  }
  return map[s] || s
}

function formatTime(v) {
  return v ? String(v).replace('T', ' ').slice(0, 16) : ''
}

function stepsOf(s) {
  const flow = ['pending', 'paid', 'shipped', 'received', 'completed']
  if (s === 'cancelled') return [{ label: t('orders.status.cancelled'), done: true }]
  const idx = flow.indexOf(s)
  return flow.map((key, i) => ({ label: t(`orders.status.${key}`), done: i <= idx }))
}

function hasActiveAfterSale(order) {
  return ['applied', 'seller_approved', 'returning', 'returned', 'arbitrating'].includes(order.afterSaleStatus)
}

async function load() {
  if (view.value === 'afterSales') {
    await loadAfterSales()
    return
  }
  loading.value = true
  try {
    const data = await api.orders({ view: view.value, status: status.value, page: page.value, size })
    orders.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

async function loadAfterSales() {
  asLoading.value = true
  try {
    const data = await api.afterSales({ side: asSide.value, status: status.value, page: asPage.value, size })
    afterSales.value = data.records
    asTotal.value = data.total
  } finally {
    asLoading.value = false
  }
}

function syncQuery() {
  const query = { view: view.value, status: status.value }
  router.replace({ path: '/orders', query })
}

function switchView() {
  status.value = 'all'
  page.value = 1
  asPage.value = 1
  syncQuery()
  load()
}

function changeStatus(value) {
  status.value = value
  page.value = 1
  asPage.value = 1
  syncQuery()
  load()
}

function changeAsSide() {
  status.value = 'all'
  asPage.value = 1
  syncQuery()
  loadAfterSales()
}

function changePage(p) {
  page.value = p
  load()
}

function changeAsPage(p) {
  asPage.value = p
  loadAfterSales()
}

/* ---------------- 支付 ---------------- */
const payVisible = ref(false)
const paying = ref(false)
const mockPaying = ref(false)
const payment = ref(null)
const payRemain = ref(0)
let payTimer = null

const remainText = computed(() => {
  const m = String(Math.floor(payRemain.value / 60)).padStart(2, '0')
  const s = String(payRemain.value % 60).padStart(2, '0')
  return `${m}:${s}`
})

function toTimestamp(v) {
  if (!v) return 0
  const text = String(v).replace('T', ' ').replace(/(\.\d{3})\d+/, '$1')
  const time = new Date(text).getTime()
  return Number.isNaN(time) ? 0 : time
}

function startCountdown() {
  stopCountdown()
  const tick = () => {
    const end = toTimestamp(payment.value?.expireAt) || Date.now() + 15 * 60 * 1000
    payRemain.value = Math.max(0, Math.floor((end - Date.now()) / 1000))
    if (!payRemain.value) stopCountdown()
  }
  tick()
  payTimer = setInterval(tick, 1000)
}

function stopCountdown() {
  if (payTimer) clearInterval(payTimer)
  payTimer = null
}

async function openPay(order) {
  paying.value = true
  try {
    payment.value = await api.createPayment({ orderId: order.id, channel: 'mock' })
    payVisible.value = true
    startCountdown()
  } finally {
    paying.value = false
  }
}

async function doMockPay() {
  mockPaying.value = true
  try {
    await api.mockPay(payment.value.paymentNo)
    ElMessage.success(t('orders.paidSuccess'))
    payVisible.value = false
    load()
  } finally {
    mockPaying.value = false
  }
}

/* ---------------- 发货 / 物流 ---------------- */
const shipVisible = ref(false)
const shipping = ref(false)
const shipForm = reactive({ id: null, carrierCode: 'mock', trackingNo: '' })

const trackingVisible = ref(false)
const trackingLoading = ref(false)
const tracking = ref(null)

function openShip(order) {
  Object.assign(shipForm, { id: order.id, carrierCode: 'mock', trackingNo: '' })
  shipVisible.value = true
}

async function submitShip() {
  shipping.value = true
  try {
    await api.shipOrder(shipForm.id, {
      carrierCode: shipForm.carrierCode,
      trackingNo: shipForm.trackingNo || null
    })
    shipVisible.value = false
    ElMessage.success(t('orders.ship.success'))
    load()
  } finally {
    shipping.value = false
  }
}

async function openTracking(order) {
  tracking.value = null
  trackingVisible.value = true
  trackingLoading.value = true
  try {
    tracking.value = await api.orderTracking(order.id)
  } catch (e) {
    trackingVisible.value = false
  } finally {
    trackingLoading.value = false
  }
}

/* ---------------- 售后 ---------------- */
const afterSaleVisible = ref(false)
const asSubmitting = ref(false)
const asForm = reactive({
  orderId: null,
  type: 'refund_only',
  reasonCode: 'not_received',
  description: '',
  amount: 0,
  maxAmount: 0,
  images: []
})

const asDetailVisible = ref(false)
const asDetailLoading = ref(false)
const asDetail = ref(null)
const asReply = ref('')

const returnVisible = ref(false)
const returning = ref(false)
const returnForm = reactive({ id: null, carrierCode: 'mock', trackingNo: '' })

function openAfterSale(order) {
  Object.assign(asForm, {
    orderId: order.id,
    type: 'refund_only',
    reasonCode: 'not_received',
    description: '',
    amount: Number(order.amount),
    maxAmount: Number(order.amount),
    images: []
  })
  afterSaleVisible.value = true
}

async function uploadEvidence(options) {
  try {
    const data = await api.uploadImage(options.file, 'after_sale')
    asForm.images.push(data.url)
  } catch (e) {
    /* 上传失败已由拦截器提示 */
  }
}

async function submitAfterSale() {
  if (!asForm.type || !asForm.reasonCode) {
    ElMessage.warning(t('orders.afterSale.chooseRequired'))
    return
  }
  asSubmitting.value = true
  try {
    await api.applyAfterSale({
      orderId: asForm.orderId,
      type: asForm.type,
      reasonCode: asForm.reasonCode,
      description: asForm.description,
      amount: asForm.amount,
      images: asForm.images
    })
    afterSaleVisible.value = false
    ElMessage.success(t('orders.afterSale.submitted'))
    load()
  } finally {
    asSubmitting.value = false
  }
}

function isAsBuyer(item) {
  return item.buyerId === uid.value
}

async function openAsDetail(item) {
  asDetailVisible.value = true
  asDetailLoading.value = true
  try {
    asDetail.value = await api.afterSaleDetail(item.id)
  } finally {
    asDetailLoading.value = false
  }
}

async function refreshAsDetail(id) {
  asDetail.value = await api.afterSaleDetail(id)
  load()
}

async function handleAs(item, action) {
  let reply = ''
  if (action === 'reject') {
    const { value } = await ElMessageBox.prompt(t('orders.afterSale.rejectPrompt'), t('orders.afterSale.rejectTitle'), {
      inputType: 'textarea',
      inputValidator: (v) => !!(v && v.trim()) || t('orders.afterSale.rejectRequired'),
      confirmButtonText: t('orders.reject'),
      cancelButtonText: t('common.cancel')
    })
    reply = value.trim()
  } else if (action === 'confirm_return') {
    await ElMessageBox.confirm(t('orders.afterSale.confirmReturnQuestion'), t('orders.confirmRefund'), { type: 'warning' })
    reply = t('orders.afterSale.replyConfirmed')
  } else {
    const { value } = await ElMessageBox.prompt(t('orders.afterSale.approvePrompt'), t('orders.approveAs'), {
      inputPlaceholder: t('orders.afterSale.approvePlaceholder'),
      confirmButtonText: t('orders.approve'),
      cancelButtonText: t('common.cancel')
    })
    reply = value || ''
  }
  await api.sellerHandleAfterSale(item.id, { action, reply })
  ElMessage.success(t('orders.afterSale.handled'))
  if (asDetailVisible.value && asDetail.value?.id === item.id) await refreshAsDetail(item.id)
  else load()
}

function openReturn(item) {
  Object.assign(returnForm, { id: item.id, carrierCode: 'mock', trackingNo: '' })
  returnVisible.value = true
}

async function submitReturn() {
  if (!returnForm.trackingNo.trim()) {
    ElMessage.warning(t('orders.return.trackingRequired'))
    return
  }
  returning.value = true
  try {
    await api.returnShipAfterSale(returnForm.id, {
      carrierCode: returnForm.carrierCode,
      trackingNo: returnForm.trackingNo.trim()
    })
    returnVisible.value = false
    ElMessage.success(t('orders.return.submitted'))
    if (asDetailVisible.value && asDetail.value?.id === returnForm.id) await refreshAsDetail(returnForm.id)
    else load()
  } finally {
    returning.value = false
  }
}

async function escalate(item) {
  await ElMessageBox.confirm(t('orders.afterSale.escalateQuestion'), t('orders.escalate'), { type: 'warning' })
  await api.escalateAfterSale(item.id)
  ElMessage.success(t('orders.afterSale.escalated'))
  if (asDetailVisible.value && asDetail.value?.id === item.id) await refreshAsDetail(item.id)
  else load()
}

async function cancelAs(item) {
  await ElMessageBox.confirm(t('orders.afterSale.cancelQuestion'), t('orders.cancelAs'), { type: 'warning' })
  await api.cancelAfterSale(item.id)
  ElMessage.success(t('orders.afterSale.cancelled'))
  if (asDetailVisible.value && asDetail.value?.id === item.id) {
    await refreshAsDetail(item.id)
    asDetailVisible.value = false
  } else load()
}

async function addEvidence() {
  if (!asReply.value.trim()) {
    ElMessage.warning(t('orders.afterSale.noteRequired'))
    return
  }
  await api.addAfterSaleEvidence(asDetail.value.id, { content: asReply.value.trim() })
  asReply.value = ''
  ElMessage.success(t('orders.afterSale.noteAdded'))
  refreshAsDetail(asDetail.value.id)
}

/* ---------------- 订单操作 ---------------- */
async function cancel(order) {
  const { value } = await ElMessageBox.prompt(t('orders.cancelPrompt'), t('orders.cancelOrder'), {
    confirmButtonText: t('orders.cancelConfirm'),
    cancelButtonText: t('orders.cancelThinkAgain'),
    inputPlaceholder: t('orders.cancelPlaceholder')
  })
  await api.cancelOrder(order.id, value || t('orders.buyerCancelReason'))
  ElMessage.success(t('orders.cancelledSuccess'))
  load()
}

async function receive(order) {
  await api.receiveOrder(order.id)
  ElMessage.success(t('orders.receivedSuccess'))
  load()
}

async function complete(order) {
  await api.completeOrder(order.id)
  ElMessage.success(t('orders.completedSuccess'))
  load()
}

function canReview(order, role) {
  if (!['received', 'completed'].includes(order.status)) return false
  return role === 'buyer' ? !order.buyerReviewed : !order.sellerReviewed
}

function openReview(order, role) {
  reviewForm.orderId = order.id
  reviewForm.rating = 5
  reviewForm.content = ''
  reviewTarget.value = role === 'buyer'
    ? t('orders.review.sellerTarget', { name: order.sellerName })
    : t('orders.review.buyerTarget', { name: order.buyerName })
  reviewVisible.value = true
}

async function submitReview() {
  submitting.value = true
  try {
    await api.createReview({ ...reviewForm })
    ElMessage.success(t('orders.review.submitted'))
    reviewVisible.value = false
    load()
  } finally {
    submitting.value = false
  }
}

function showDetail(order) {
  currentOrder.value = order
  detailVisible.value = true
}

onMounted(load)
onBeforeUnmount(stopCountdown)
</script>

<style scoped>
.orders-toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 18px;
}

.status-chips {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

.status-chips button {
  border: 1px solid var(--line);
  background: #fff;
  border-radius: 999px;
  padding: 6px 14px;
  font-size: 12px;
  color: var(--muted);
  cursor: pointer;
}

.status-chips button.active {
  background: var(--brand);
  border-color: var(--brand);
  color: #fff;
  font-weight: 600;
}

.as-side {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 16px;
  font-size: 12px;
}

.order-list {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-height: 160px;
}

.order-card {
  padding: 0;
  overflow: hidden;
}

.order-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 12px 20px;
  background: #faf8f3;
  border-bottom: 1px solid var(--line);
  font-size: 12px;
  color: var(--muted);
  gap: 12px;
}

.head-left {
  display: flex;
  gap: 16px;
  flex-wrap: wrap;
  align-items: center;
}

.head-tags {
  display: flex;
  gap: 8px;
  align-items: center;
  flex-wrap: wrap;
}

.order-no {
  color: #3f4e57;
  font-weight: 600;
}

.deadline {
  color: #a5761c;
  font-weight: 600;
}

.order-body {
  display: flex;
  gap: 18px;
  padding: 18px 20px;
  align-items: center;
}

.cover {
  width: 72px;
  height: 96px;
  border-radius: 8px;
  overflow: hidden;
  background: #eee9de;
  flex-shrink: 0;
  cursor: pointer;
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
  font-size: 11px;
  padding: 6px;
  text-align: center;
}

.main {
  flex: 1;
  min-width: 0;
}

.main h3 {
  font-size: 16px;
  margin-bottom: 6px;
  cursor: pointer;
}

.main h3:hover {
  color: var(--brand);
}

.main p {
  font-size: 12px;
  margin: 0 0 6px;
}

.remark {
  color: #8a6a3a;
}

.steps {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
  margin-top: 10px;
}

.step {
  font-size: 11px;
  color: #a5afb4;
  padding: 2px 8px;
  border-radius: 999px;
  background: #f3f1eb;
}

.step.done {
  background: var(--brand-soft);
  color: var(--brand-dark);
  font-weight: 600;
}

.amount {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 4px;
  flex-shrink: 0;
}

.amount .price {
  font-size: 22px;
}

.qty {
  font-size: 12px;
  color: var(--muted);
}

.address-line {
  display: flex;
  gap: 8px;
  align-items: center;
  padding: 0 20px 12px;
  font-size: 12px;
  color: #3f4e57;
  flex-wrap: wrap;
}

.address-line .el-icon {
  color: var(--brand);
}

.order-foot {
  display: flex;
  justify-content: flex-end;
  align-items: center;
  gap: 8px;
  padding: 12px 20px;
  border-top: 1px dashed var(--line);
}

.actions {
  display: flex;
  gap: 8px;
  align-items: center;
  flex-wrap: wrap;
}

.hint {
  font-size: 12px;
  color: var(--muted);
  margin-right: 6px;
}

.cancel-reason {
  font-size: 12px;
  color: var(--danger);
}

.as-body {
  display: flex;
  gap: 18px;
  align-items: flex-start;
  padding: 18px 20px;
}

.as-main {
  flex: 1;
  min-width: 0;
}

.as-main h3 {
  font-size: 16px;
  margin-bottom: 8px;
}

.as-main p {
  font-size: 12px;
  margin: 0 0 6px;
}

.as-desc {
  color: #4a5a63;
  background: #faf8f2;
  border-radius: 8px;
  padding: 8px 10px;
  line-height: 1.7;
}

.pager {
  display: flex;
  justify-content: center;
  margin-top: 24px;
}

.review-target {
  font-size: 13px;
  color: var(--muted);
  margin-bottom: 12px;
}

.review-input {
  margin-top: 14px;
}

.cashier {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.cashier-tip {
  margin: 0;
  font-size: 12px;
  color: var(--muted);
  background: var(--accent-soft);
  border-radius: 10px;
  padding: 8px 12px;
}

.cashier-amount {
  text-align: center;
  font-size: 36px;
  font-weight: 800;
  color: var(--danger);
}

.cashier-amount small {
  font-size: 18px;
  margin-right: 2px;
}

.countdown {
  color: var(--danger);
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.cashier-url,
.cashier-note {
  margin: 0;
  font-size: 11px;
  color: #9aa7ae;
  word-break: break-all;
}

.track-line {
  margin-top: 20px;
  padding-left: 4px;
}

.track-item strong {
  font-size: 13px;
}

.track-item p {
  margin: 4px 0 0;
  font-size: 12px;
  color: #4a5a63;
}

.small {
  margin-left: 10px;
  font-size: 12px;
}

.evidence-upload {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.evidence-item {
  position: relative;
  width: 74px;
  height: 74px;
  border-radius: 8px;
  overflow: hidden;
  border: 1px solid var(--line);
}

.evidence-item img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.evidence-item .remove {
  position: absolute;
  top: 2px;
  right: 2px;
  color: #fff;
  background: rgba(0, 0, 0, 0.45);
  border-radius: 50%;
  cursor: pointer;
}

.add-box {
  width: 74px;
  height: 74px;
  border: 1px dashed var(--line);
  border-radius: 8px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  color: var(--muted);
  font-size: 11px;
  cursor: pointer;
}

.as-images {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  margin-top: 14px;
}

.as-images img {
  width: 84px;
  height: 84px;
  border-radius: 8px;
  object-fit: cover;
  border: 1px solid var(--line);
}

.as-timeline {
  margin-top: 18px;
}

.as-timeline h4 {
  font-size: 14px;
  margin-bottom: 12px;
}

.as-ops {
  display: flex;
  gap: 8px;
  align-items: center;
  flex-wrap: wrap;
  border-top: 1px dashed var(--line);
  padding-top: 14px;
  margin-top: 8px;
}

.as-ops .el-input {
  width: 220px;
}

@media (max-width: 700px) {
  .order-body {
    flex-wrap: wrap;
  }
  .amount {
    width: 100%;
    align-items: flex-start;
  }
  .as-body {
    flex-wrap: wrap;
  }
}
</style>
