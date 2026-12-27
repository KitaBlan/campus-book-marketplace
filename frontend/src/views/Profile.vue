<template>
  <div class="page profile-page">
    <div class="profile-head card">
      <div class="avatar-wrap">
        <img v-if="user?.avatar" :src="user.avatar" alt="" />
        <span v-else>{{ (store.nickname || t('common.classmate'))[0] }}</span>
      </div>
      <div class="identity">
        <h1>{{ user?.nickname || user?.username }}</h1>
        <p>
          <el-tag size="small" :type="store.isAdmin ? 'warning' : 'success'" effect="plain">
            {{ store.isAdmin ? t('profile.roleAdmin') : t('profile.roleStudent') }}
          </el-tag>
          <span class="muted">@{{ user?.username }}</span>
          <span class="muted">{{ t('profile.joinedAt', { date: formatDate(user?.createdAt) }) }}</span>
        </p>
        <p class="muted">{{ user?.email || t('profile.emailEmpty') }} · {{ user?.phone || t('profile.phoneEmpty') }}</p>
      </div>
      <div class="credit-box">
        <el-progress type="circle" :percentage="user?.creditScore ?? 60" :width="92" :color="creditColor"
          :stroke-width="8">
          <template #default>
            <div class="credit-num">{{ user?.creditScore ?? 60 }}</div>
            <div class="credit-label">{{ t('profile.creditScore') }}</div>
          </template>
        </el-progress>
        <div class="credit-meta">
          <p><strong>{{ stats.reviewCount || 0 }}</strong> {{ t('profile.reviewCount') }}</p>
          <p><strong>{{ stats.avgRating ? Number(stats.avgRating).toFixed(1) : '—' }}</strong> {{ t('profile.avgRating') }}</p>
          <p v-if="user?.verified" class="verified"><el-icon><CircleCheckFilled /></el-icon> {{ t('profile.verified') }}</p>
          <p v-else class="unverified">{{ t('profile.unverifiedTip') }}</p>
        </div>
      </div>
    </div>

    <div class="profile-body card">
      <el-tabs v-model="tab">
        <el-tab-pane :label="t('profile.tabProfile')" name="profile">
          <el-form :model="profileForm" label-width="90px" class="form-narrow">
            <el-form-item :label="t('profile.nickname')">
              <el-input v-model="profileForm.nickname" maxlength="30" />
            </el-form-item>
            <el-form-item :label="t('profile.phone')">
              <el-input v-model="profileForm.phone" maxlength="11" :placeholder="t('profile.phonePlaceholder')" />
            </el-form-item>
            <el-form-item :label="t('profile.smsCode')">
              <div class="code-row">
                <el-input v-model="profileForm.smsCode" maxlength="6" :placeholder="t('profile.smsCodePlaceholder')" />
                <el-button :disabled="profileSmsCountdown > 0" :loading="sendingProfileSms" @click="sendProfileCode">
                  {{ profileSmsCountdown > 0 ? t('profile.resendIn', { seconds: profileSmsCountdown }) : t('profile.sendCode') }}
                </el-button>
              </div>
              <span class="muted small">{{ t('profile.phoneChangeHint') }}</span>
            </el-form-item>
            <el-form-item :label="t('profile.email')">
              <el-input v-model="profileForm.email" />
            </el-form-item>
            <el-form-item :label="t('profile.avatar')">
              <el-upload :show-file-list="false" :http-request="uploadAvatar" accept="image/*">
                <el-button>{{ t('profile.uploadAvatar') }}</el-button>
              </el-upload>
              <span class="muted small" v-if="profileForm.avatar">{{ t('profile.avatarSet') }}</span>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="saving" @click="saveProfile">{{ t('profile.saveProfile') }}</el-button>
            </el-form-item>
          </el-form>
        </el-tab-pane>

        <el-tab-pane :label="t('profile.tabSecurity')" name="security">
          <el-form ref="pwdRef" :model="pwdForm" :rules="pwdRules" label-width="100px" class="form-narrow">
            <el-form-item :label="t('profile.oldPassword')" prop="oldPassword">
              <el-input v-model="pwdForm.oldPassword" type="password" show-password />
            </el-form-item>
            <el-form-item :label="t('profile.newPassword')" prop="newPassword">
              <el-input v-model="pwdForm.newPassword" type="password" show-password :placeholder="t('auth.passwordHint')" />
            </el-form-item>
            <el-form-item :label="t('profile.confirmNewPassword')" prop="confirm">
              <el-input v-model="pwdForm.confirm" type="password" show-password />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="changing" @click="changePassword">{{ t('profile.changePassword') }}</el-button>
            </el-form-item>
          </el-form>
          <el-alert type="info" :closable="false" show-icon class="security-tip"
            :title="t('profile.securityTip')" />
        </el-tab-pane>

        <el-tab-pane :label="t('profile.tabVerify')" name="verify">
          <el-card shadow="never" class="sub-card" v-loading="verifyLoading">
            <template #header>
              <div class="verify-head">
                <strong>{{ t('profile.verifyTitle') }}</strong>
                <el-tag :type="verifyTagType" size="small" effect="plain">{{ verifyText }}</el-tag>
              </div>
            </template>

            <div v-if="verify.status === 'verified'" class="verify-done">
              <el-descriptions :column="1" border size="small">
                <el-descriptions-item :label="t('profile.name')">{{ verify.realName || '—' }}</el-descriptions-item>
                <el-descriptions-item :label="t('profile.idNo')">{{ verify.idNo || '—' }}</el-descriptions-item>
                <el-descriptions-item :label="t('profile.channel')">{{ verify.channel || 'mock' }}</el-descriptions-item>
                <el-descriptions-item :label="t('profile.verifyTime')">{{ formatDate(verify.verifiedAt) || '—' }}</el-descriptions-item>
              </el-descriptions>
              <p class="muted small-note">{{ t('profile.verifyNote') }}</p>
            </div>

            <div v-else>
              <el-alert v-if="verify.status === 'rejected'" type="error" :closable="false" show-icon
                class="verify-alert" :title="t('profile.verifyRejected', { reason: verify.rejectReason || t('profile.verifyFailDefault') })" />
              <el-alert type="info" :closable="false" show-icon class="verify-alert"
                :title="t('profile.verifyDemoTitle')" />
              <el-form ref="realNameRef" :model="verifyForm" :rules="realNameRules" label-width="90px" class="form-narrow">
                <el-form-item :label="t('profile.realName')" prop="realName">
                  <el-input v-model="verifyForm.realName" maxlength="50" :placeholder="t('profile.realNamePlaceholder')" />
                </el-form-item>
                <el-form-item :label="t('profile.idNo')" prop="idNo">
                  <el-input v-model="verifyForm.idNo" maxlength="18" :placeholder="t('profile.idNoPlaceholder')" />
                </el-form-item>
                <el-form-item :label="t('profile.phone')" prop="phone">
                  <el-input v-model="verifyForm.phone" maxlength="11" :placeholder="t('profile.verifyPhonePlaceholder')" />
                </el-form-item>
                <el-form-item :label="t('profile.smsCode')" prop="smsCode">
                  <div class="code-row">
                    <el-input v-model="verifyForm.smsCode" maxlength="6" :placeholder="t('profile.smsCodePlaceholder')" />
                    <el-button :disabled="smsCountdown > 0" :loading="sendingSms" @click="sendVerifyCode">
                      {{ smsCountdown > 0 ? t('profile.resendIn', { seconds: smsCountdown }) : t('profile.sendCode') }}
                    </el-button>
                  </div>
                </el-form-item>
                <el-form-item>
                  <el-button type="primary" :loading="verifySubmitting" @click="submitVerify">{{ t('profile.submitVerify') }}</el-button>
                  <span class="muted small">{{ t('profile.verifyPassTip') }}</span>
                </el-form-item>
              </el-form>
            </div>
          </el-card>
        </el-tab-pane>

        <el-tab-pane :label="t('profile.tabPrivacy')" name="privacy">
          <div class="privacy-grid">
            <el-card shadow="never" class="sub-card">
              <template #header><strong>{{ t('profile.consentTitle') }}</strong></template>
              <p class="muted small-note">{{ t('profile.consentNote', { version: policyVersion }) }}</p>
              <el-checkbox v-model="privacyChecked.privacy" class="policy-check">{{ t('profile.agreePrivacy') }}</el-checkbox>
              <el-checkbox v-model="privacyChecked.terms" class="policy-check">{{ t('profile.agreeTerms') }}</el-checkbox>
              <div class="policy-actions">
                <el-button type="primary" size="small" :loading="consentSaving" @click="agreePolicy">{{ t('profile.recordConsent') }}</el-button>
              </div>
              <el-divider />
              <h4 class="sub-title">{{ t('profile.consentRecords') }}</h4>
              <el-table :data="consentList.slice(0, 5)" size="small" :empty-text="t('profile.noConsent')">
                <el-table-column :label="t('profile.colPolicy')" width="90">
                  <template #default="{ row }">{{ policyText(row.policyType) }}</template>
                </el-table-column>
                <el-table-column prop="policyVersion" :label="t('profile.colVersion')" width="90" />
                <el-table-column :label="t('profile.colAction')" width="80">
                  <template #default="{ row }">
                    <el-tag size="small" :type="row.action === 'accept' ? 'success' : 'info'">
                      {{ row.action === 'accept' ? t('profile.accept') : t('profile.withdraw') }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column :label="t('profile.colTime')">
                  <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
                </el-table-column>
              </el-table>
            </el-card>

            <el-card shadow="never" class="sub-card">
              <template #header><strong>{{ t('profile.dataTitle') }}</strong></template>
              <h4 class="sub-title">{{ t('profile.exportTitle') }}</h4>
              <p class="muted small-note">{{ t('profile.exportNote') }}</p>
              <el-button :loading="exporting" @click="exportData">{{ t('profile.exportBtn') }}</el-button>
              <el-divider />
              <h4 class="sub-title">{{ t('profile.privacyRequests') }}</h4>
              <el-table :data="privacyRequests.slice(0, 5)" size="small" :empty-text="t('profile.noRequests')">
                <el-table-column :label="t('profile.colType')" width="80">
                  <template #default="{ row }">{{ row.type === 'export' ? t('profile.exportType') : t('profile.deleteType') }}</template>
                </el-table-column>
                <el-table-column :label="t('profile.colStatus')" width="90">
                  <template #default="{ row }">
                    <el-tag size="small" type="success" effect="plain">
                      {{ row.status === 'completed' ? t('profile.completed') : row.status }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column :label="t('profile.colTime')">
                  <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
                </el-table-column>
              </el-table>
              <el-divider />
              <h4 class="sub-title danger-title">{{ t('profile.deleteAccountTitle') }}</h4>
              <p class="muted small-note">{{ t('profile.deleteNote') }}</p>
              <el-button type="danger" plain @click="openDelete">{{ t('profile.deleteAccountBtn') }}</el-button>
            </el-card>
          </div>
        </el-tab-pane>

        <el-tab-pane :label="t('profile.tabAddress')" name="address">
          <div class="address-head">
            <span class="muted">{{ t('profile.addressTip') }}</span>
            <el-button type="primary" plain size="small" @click="openAddress()">{{ t('profile.addAddress') }}</el-button>
          </div>
          <div class="address-list">
            <div v-for="a in addresses" :key="a.id" class="address-item">
              <div class="addr-main">
                <strong>{{ a.receiver }} {{ a.phone }}</strong>
                <el-tag v-if="a.isDefault === 1" size="small" type="success" effect="plain">{{ t('profile.defaultTag') }}</el-tag>
                <p>{{ a.region }} {{ a.detail }}</p>
              </div>
              <div class="addr-actions">
                <el-button text size="small" @click="openAddress(a)">{{ t('common.edit') }}</el-button>
                <el-button text size="small" type="danger" @click="removeAddress(a)">{{ t('common.delete') }}</el-button>
              </div>
            </div>
            <el-empty v-if="!addresses.length" :description="t('profile.noAddresses')" :image-size="70" />
          </div>
        </el-tab-pane>

        <el-tab-pane :label="t('profile.tabReviews')" name="reviews">
          <div class="review-list">
            <div v-for="r in reviews" :key="r.id" class="review-item">
              <div class="avatar">{{ (r.fromUserName || t('common.classmate'))[0] }}</div>
              <div>
                <div class="review-top">
                  <strong>{{ r.fromUserName }}</strong>
                  <el-rate :model-value="r.rating" disabled size="small" />
                  <time>{{ formatDate(r.createdAt) }}</time>
                </div>
                <p>{{ r.content || t('profile.reviewEmpty') }}</p>
              </div>
            </div>
            <el-empty v-if="!reviews.length" :description="t('profile.noReviews')" :image-size="70" />
          </div>
        </el-tab-pane>

        <el-tab-pane :label="t('profile.tabFeedback')" name="feedback">
          <div class="feedback-layout">
            <el-form :model="feedbackForm" label-width="80px" class="form-narrow">
              <el-form-item :label="t('profile.type')">
                <el-select v-model="feedbackForm.type">
                  <el-option v-for="opt in feedbackTypes" :key="opt.value" :label="opt.label" :value="opt.value" />
                </el-select>
              </el-form-item>
              <el-form-item :label="t('profile.content')">
                <el-input v-model="feedbackForm.content" type="textarea" :rows="4" maxlength="1000" show-word-limit />
              </el-form-item>
              <el-form-item :label="t('profile.contact')">
                <el-input v-model="feedbackForm.contact" :placeholder="t('profile.contactPlaceholder')" />
              </el-form-item>
              <el-form-item>
                <el-button type="primary" @click="submitFeedback">{{ t('profile.submitFeedback') }}</el-button>
              </el-form-item>
            </el-form>
            <div class="my-feedback">
              <h4>{{ t('profile.myFeedback') }}</h4>
              <div v-for="f in feedbackList" :key="f.id" class="fb-item">
                <div class="fb-top">
                  <strong>{{ feedbackTypeText(f.type) }}</strong>
                  <el-tag size="small" :type="f.status === 'processed' ? 'success' : 'warning'">
                    {{ f.status === 'processed' ? t('profile.processed') : t('profile.pending') }}
                  </el-tag>
                </div>
                <p>{{ f.content }}</p>
                <p v-if="f.reply" class="reply">{{ t('profile.officialReply', { reply: f.reply }) }}</p>
              </div>
              <el-empty v-if="!feedbackList.length" :description="t('profile.noFeedback')" :image-size="60" />
            </div>
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>

    <el-dialog v-model="deleteVisible" :title="t('profile.deleteAccountTitle')" width="440px">
      <el-alert type="error" :closable="false" show-icon class="verify-alert"
        :title="t('profile.deleteAlert')" />
      <el-form label-width="90px">
        <el-form-item :label="t('profile.loginPassword')">
          <el-input v-model="deleteForm.password" type="password" show-password :placeholder="t('profile.loginPasswordPlaceholder')" />
        </el-form-item>
        <el-form-item :label="t('profile.deleteReason')">
          <el-input v-model="deleteForm.reason" type="textarea" :rows="2" maxlength="200" show-word-limit
            :placeholder="t('profile.deleteReasonPlaceholder')" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="deleteVisible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="danger" :loading="deleting" @click="confirmDelete">{{ t('profile.confirmDelete') }}</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="addressVisible" :title="addressForm.id ? t('profile.editAddressTitle') : t('profile.addAddressTitle')" width="460px">
      <el-form :model="addressForm" label-width="80px">
        <el-form-item :label="t('profile.receiver')"><el-input v-model="addressForm.receiver" /></el-form-item>
        <el-form-item :label="t('profile.phone')"><el-input v-model="addressForm.phone" maxlength="11" /></el-form-item>
        <el-form-item :label="t('profile.region')"><el-input v-model="addressForm.region" :placeholder="t('profile.regionPlaceholder')" /></el-form-item>
        <el-form-item :label="t('profile.detail')"><el-input v-model="addressForm.detail" /></el-form-item>
        <el-form-item :label="t('profile.setDefault')"><el-switch v-model="addressForm.isDefault" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addressVisible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" @click="saveAddress">{{ t('common.save') }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '@/api'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const { t } = useI18n()
const store = useUserStore()
const tab = ref('profile')
const user = computed(() => store.user || {})
const stats = ref({})
const saving = ref(false)
const changing = ref(false)
const pwdRef = ref()
const reviews = ref([])
const addresses = ref([])
const feedbackList = ref([])
const addressVisible = ref(false)

const profileForm = reactive({ nickname: '', phone: '', smsCode: '', email: '', avatar: '' })
const sendingProfileSms = ref(false)
const profileSmsCountdown = ref(0)
let profileSmsTimer = null
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirm: '' })
const addressForm = reactive({ id: null, receiver: '', phone: '', region: '', detail: '', isDefault: false })
const feedbackForm = reactive({ type: 'suggestion', content: '', contact: '' })
const feedbackTypes = computed(() => [
  { value: 'suggestion', label: t('profile.fbSuggestion') },
  { value: 'dispute', label: t('profile.fbDispute') },
  { value: 'bug', label: t('profile.fbBug') },
  { value: 'other', label: t('profile.fbOther') }
])

function feedbackTypeText(value) {
  const map = {
    suggestion: t('profile.fbSuggestion'),
    dispute: t('profile.fbDispute'),
    bug: t('profile.fbBug'),
    other: t('profile.fbOther')
  }
  return map[value] || value
}

/* 实名认证 */
const verify = ref({ status: 'unverified' })
const verifyLoading = ref(false)
const verifySubmitting = ref(false)
const realNameRef = ref()
const sendingSms = ref(false)
const smsCountdown = ref(0)
let smsTimer = null
const verifyForm = reactive({ realName: '', idNo: '', phone: '', smsCode: '' })

const realNameRules = computed(() => ({
  realName: [{ required: true, message: t('profile.realNameRequired'), trigger: 'blur' }],
  idNo: [
    { required: true, message: t('profile.idNoRequired'), trigger: 'blur' },
    { pattern: /^\d{17}[\dXx]$/, message: t('profile.idNoInvalid'), trigger: 'blur' }
  ],
  phone: [
    { required: true, message: t('profile.phoneRequired'), trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: t('auth.phoneInvalid'), trigger: 'blur' }
  ],
  smsCode: [
    { required: true, message: t('profile.codeRequired'), trigger: 'blur' },
    { pattern: /^\d{6}$/, message: t('profile.codeInvalid'), trigger: 'blur' }
  ]
}))

const verifyText = computed(() => ({
  verified: t('profile.statusVerified'),
  pending: t('profile.statusPending'),
  rejected: t('profile.statusRejected'),
  unverified: t('profile.statusUnverified')
}[verify.value.status] || t('profile.statusUnverified')))

const verifyTagType = computed(() => ({
  verified: 'success',
  pending: 'warning',
  rejected: 'danger',
  unverified: 'info'
}[verify.value.status] || 'info'))

/* 隐私与账号 */
const policyVersion = '2026-01'
const privacyChecked = reactive({ privacy: false, terms: false })
const consentList = ref([])
const privacyRequests = ref([])
const consentSaving = ref(false)
const exporting = ref(false)
const deleteVisible = ref(false)
const deleting = ref(false)
const deleteForm = reactive({ password: '', reason: '' })

const pwdRules = computed(() => ({
  oldPassword: [{ required: true, message: t('profile.oldPasswordRequired'), trigger: 'blur' }],
  newPassword: [
    { required: true, message: t('profile.newPasswordRequired'), trigger: 'blur' },
    { pattern: /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).{8,20}$/, message: t('auth.passwordRule'), trigger: 'blur' }
  ],
  confirm: [
    { required: true, message: t('profile.confirmPasswordRequired'), trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== pwdForm.newPassword) callback(new Error(t('profile.passwordMismatch')))
        else callback()
      },
      trigger: 'blur'
    }
  ]
}))

const creditColor = computed(() => {
  const score = user.value?.creditScore ?? 60
  if (score >= 85) return '#4f8a5b'
  if (score >= 70) return '#d99a2b'
  return '#c0504d'
})

function formatDate(v) {
  return v ? String(v).replace('T', ' ').slice(0, 16) : ''
}

function fillProfile() {
  Object.assign(profileForm, {
    nickname: user.value.nickname || '',
    phone: user.value.phone || '',
    smsCode: '',
    email: user.value.email || '',
    avatar: user.value.avatar || ''
  })
}

async function loadAll() {
  await store.refresh()
  fillProfile()
  try {
    stats.value = await api.userStats()
  } catch (e) {}
  reviews.value = await api.userReviews(store.user.id)
  addresses.value = await api.addresses()
  const fb = await api.myFeedback({ page: 1, size: 10 })
  feedbackList.value = fb.records
  loadVerify()
  loadPrivacy()
}

async function uploadAvatar(options) {
  try {
    const data = await api.uploadImage(options.file, 'avatar')
    profileForm.avatar = data.url
    ElMessage.success(t('profile.avatarUploaded'))
  } catch (e) {}
}

async function sendProfileCode() {
  if (!/^1[3-9]\d{9}$/.test(profileForm.phone)) {
    ElMessage.warning(t('profile.phoneInvalid'))
    return
  }
  sendingProfileSms.value = true
  try {
    await api.sendSms({ phone: profileForm.phone, scene: 'change_phone' })
    ElMessage.success(t('profile.codeSent'))
    profileSmsCountdown.value = 60
    if (profileSmsTimer) clearInterval(profileSmsTimer)
    profileSmsTimer = setInterval(() => {
      profileSmsCountdown.value -= 1
      if (profileSmsCountdown.value <= 0) {
        clearInterval(profileSmsTimer)
        profileSmsTimer = null
      }
    }, 1000)
  } finally {
    sendingProfileSms.value = false
  }
}

async function saveProfile() {
  saving.value = true
  try {
    await api.updateProfile({ ...profileForm })
    await store.refresh()
    fillProfile()
    ElMessage.success(t('profile.profileSaved'))
    stats.value = await api.userStats()
  } finally {
    saving.value = false
  }
}

async function changePassword() {
  await pwdRef.value.validate(async (valid) => {
    if (!valid) return
    changing.value = true
    try {
      const data = await api.changePassword({ oldPassword: pwdForm.oldPassword, newPassword: pwdForm.newPassword })
      store.setAuth(data)
      ElMessage.success(t('profile.passwordChanged'))
      Object.assign(pwdForm, { oldPassword: '', newPassword: '', confirm: '' })
    } finally {
      changing.value = false
    }
  })
}

async function loadVerify() {
  verifyLoading.value = true
  try {
    verify.value = await api.verificationStatus()
  } catch (e) {
    verify.value = { status: 'unverified' }
  } finally {
    verifyLoading.value = false
  }
  if (!verifyForm.phone) verifyForm.phone = user.value.phone || ''
}

async function sendVerifyCode() {
  if (!/^1[3-9]\d{9}$/.test(verifyForm.phone)) {
    ElMessage.warning(t('profile.phoneInvalid'))
    return
  }
  sendingSms.value = true
  try {
    await api.sendSms({ phone: verifyForm.phone, scene: 'realname' })
    ElMessage.success(t('profile.codeSent'))
    smsCountdown.value = 60
    if (smsTimer) clearInterval(smsTimer)
    smsTimer = setInterval(() => {
      smsCountdown.value -= 1
      if (smsCountdown.value <= 0) {
        clearInterval(smsTimer)
        smsTimer = null
      }
    }, 1000)
  } finally {
    sendingSms.value = false
  }
}

async function submitVerify() {
  const valid = await realNameRef.value.validate().catch(() => false)
  if (!valid) return
  verifySubmitting.value = true
  try {
    verify.value = await api.submitRealName({ ...verifyForm })
    if (verify.value.status === 'verified') {
      ElMessage.success(t('profile.verifySuccess'))
      await store.refresh()
      fillProfile()
      stats.value = await api.userStats()
    } else {
      ElMessage.warning(t('profile.verifyFailed', { reason: verify.value.rejectReason || t('profile.verifyRetryHint') }))
    }
  } finally {
    verifySubmitting.value = false
  }
}

async function loadPrivacy() {
  try {
    consentList.value = await api.consents()
  } catch (e) {
    consentList.value = []
  }
  try {
    privacyRequests.value = await api.privacyRequests()
  } catch (e) {
    privacyRequests.value = []
  }
}

function policyText(type) {
  const map = {
    privacy: t('profile.policyPrivacy'),
    terms: t('profile.policyTerms'),
    marketing: t('profile.policyMarketing')
  }
  return map[type] || type
}

async function agreePolicy() {
  if (!privacyChecked.privacy || !privacyChecked.terms) {
    ElMessage.warning(t('profile.agreeRequired'))
    return
  }
  consentSaving.value = true
  try {
    await api.recordConsent({ policyType: 'privacy', policyVersion, accept: true })
    await api.recordConsent({ policyType: 'terms', policyVersion, accept: true })
    ElMessage.success(t('profile.consentRecorded'))
    loadPrivacy()
  } finally {
    consentSaving.value = false
  }
}

async function exportData() {
  exporting.value = true
  try {
    const task = await api.createExport()
    ElMessage.info(t('profile.exportPending'))
    let status = task.status
    let detail = task
    for (let i = 0; i < 30 && (status === 'pending' || status === 'processing'); i += 1) {
      await new Promise((resolve) => setTimeout(resolve, 1000))
      detail = await api.exportStatus(task.id)
      status = detail.status
    }
    if (status !== 'completed') {
      ElMessage.error(t('profile.exportFailed'))
      return
    }
    const blob = await api.downloadExport(task.id)
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `bookmarket-my-data-${task.id}.json`
    a.click()
    URL.revokeObjectURL(url)
    ElMessage.success(t('profile.dataExported'))
    loadPrivacy()
  } finally {
    exporting.value = false
  }
}

function openDelete() {
  deleteForm.password = ''
  deleteForm.reason = ''
  deleteVisible.value = true
}

async function confirmDelete() {
  if (!deleteForm.password) {
    ElMessage.warning(t('profile.deletePasswordRequired'))
    return
  }
  await ElMessageBox.confirm(t('profile.deleteConfirmText'), t('profile.deleteConfirmTitle'), {
    type: 'error',
    confirmButtonText: t('profile.confirmDelete'),
    cancelButtonText: t('common.cancel')
  })
  deleting.value = true
  try {
    await api.deleteAccount({ password: deleteForm.password, reason: deleteForm.reason })
    deleteVisible.value = false
    ElMessage.success(t('profile.accountDeleted'))
    store.logout()
    router.push('/')
  } finally {
    deleting.value = false
  }
}

function openAddress(a) {
  if (a) {
    Object.assign(addressForm, { ...a, isDefault: a.isDefault === 1 })
  } else {
    Object.assign(addressForm, { id: null, receiver: '', phone: '', region: '', detail: '', isDefault: false })
  }
  addressVisible.value = true
}

async function saveAddress() {
  if (!addressForm.receiver || !addressForm.phone || !addressForm.region || !addressForm.detail) {
    ElMessage.warning(t('profile.addressIncomplete'))
    return
  }
  const payload = {
    receiver: addressForm.receiver,
    phone: addressForm.phone,
    region: addressForm.region,
    detail: addressForm.detail,
    isDefault: addressForm.isDefault
  }
  if (addressForm.id) {
    await api.updateAddress(addressForm.id, payload)
  } else {
    await api.saveAddress(payload)
  }
  addresses.value = await api.addresses()
  addressVisible.value = false
  ElMessage.success(t('profile.addressSaved'))
}

async function removeAddress(a) {
  await ElMessageBox.confirm(t('profile.addressDeleteText'), t('profile.addressDeleteTitle'), { type: 'warning' })
  await api.deleteAddress(a.id)
  addresses.value = await api.addresses()
}

async function submitFeedback() {
  if (!feedbackForm.content.trim()) {
    ElMessage.warning(t('profile.feedbackContentRequired'))
    return
  }
  await api.submitFeedback({ ...feedbackForm })
  ElMessage.success(t('profile.feedbackSubmitted'))
  feedbackForm.content = ''
  const fb = await api.myFeedback({ page: 1, size: 10 })
  feedbackList.value = fb.records
}

onMounted(loadAll)

onBeforeUnmount(() => {
  if (smsTimer) clearInterval(smsTimer)
})
</script>

<style scoped>
.profile-head {
  display: flex;
  gap: 24px;
  padding: 28px;
  align-items: center;
  flex-wrap: wrap;
}

.avatar-wrap {
  width: 84px;
  height: 84px;
  border-radius: 50%;
  overflow: hidden;
  background: linear-gradient(135deg, var(--brand), var(--brand-light));
  color: #fff;
  display: grid;
  place-items: center;
  font-size: 32px;
  font-weight: 700;
  flex-shrink: 0;
}

.avatar-wrap img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.identity {
  flex: 1;
  min-width: 200px;
}

.identity h1 {
  font-size: 26px;
  margin-bottom: 10px;
}

.identity p {
  margin: 0 0 6px;
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  align-items: center;
  font-size: 13px;
}

.credit-box {
  display: flex;
  gap: 18px;
  align-items: center;
  padding-left: 24px;
  border-left: 1px dashed var(--line);
}

.credit-num {
  font-size: 24px;
  font-weight: 800;
  color: var(--brand);
  line-height: 1.1;
}

.credit-label {
  font-size: 11px;
  color: var(--muted);
}

.credit-meta p {
  margin: 0 0 6px;
  font-size: 12px;
  color: var(--muted);
}

.credit-meta strong {
  color: var(--ink);
  font-size: 14px;
}

.verified {
  color: #4f8a5b !important;
  display: flex;
  align-items: center;
  gap: 4px;
}

.unverified {
  color: #a5761c !important;
}

.profile-body {
  margin-top: 18px;
  padding: 10px 28px 28px;
}

.form-narrow {
  max-width: 520px;
  padding-top: 10px;
}

.small {
  font-size: 12px;
  margin-left: 10px;
}

.security-tip {
  max-width: 520px;
  border-radius: 10px;
}

.address-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 14px;
  gap: 12px;
}

.address-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.address-item {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  border: 1px solid var(--line);
  border-radius: 12px;
  padding: 14px 18px;
  align-items: center;
}

.addr-main strong {
  font-size: 14px;
}

.addr-main p {
  margin: 6px 0 0;
  color: var(--muted);
  font-size: 12px;
}

.addr-main .el-tag {
  margin-left: 8px;
}

.review-list {
  display: flex;
  flex-direction: column;
  gap: 18px;
  padding-top: 10px;
}

.review-item {
  display: flex;
  gap: 12px;
}

.avatar {
  width: 38px;
  height: 38px;
  border-radius: 50%;
  background: var(--brand-soft);
  color: var(--brand);
  display: grid;
  place-items: center;
  font-weight: 700;
  flex-shrink: 0;
}

.review-top {
  display: flex;
  gap: 10px;
  align-items: center;
  flex-wrap: wrap;
}

.review-top time {
  font-size: 11px;
  color: #9aa7ae;
}

.review-item p {
  margin: 6px 0 0;
  font-size: 13px;
  color: #4a5a63;
}

.feedback-layout {
  display: flex;
  gap: 40px;
  flex-wrap: wrap;
}

.my-feedback {
  flex: 1;
  min-width: 280px;
}

.my-feedback h4 {
  font-size: 14px;
  margin: 12px 0 8px;
}

.fb-item {
  border-bottom: 1px dashed var(--line);
  padding: 12px 0;
}

.fb-top {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-bottom: 4px;
}

.fb-item p {
  margin: 0;
  font-size: 12px;
  color: var(--muted);
  line-height: 1.7;
}

.fb-item .reply {
  color: var(--brand);
  margin-top: 4px;
}

.sub-card {
  border-radius: var(--radius);
  margin-top: 12px;
}

.verify-head {
  display: flex;
  align-items: center;
  gap: 10px;
}

.verify-alert {
  border-radius: 10px;
  margin-bottom: 14px;
}

.verify-done .small-note {
  margin-top: 12px;
}

.small-note {
  font-size: 12px;
  line-height: 1.7;
  margin: 0 0 10px;
}

.code-row {
  display: flex;
  gap: 10px;
  width: 100%;
}

.privacy-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(320px, 1fr));
  gap: 16px;
}

.policy-check {
  display: flex;
  margin-bottom: 8px;
}

.policy-actions {
  margin-top: 6px;
}

.sub-title {
  font-size: 14px;
  margin: 12px 0 8px;
}

.danger-title {
  color: var(--danger);
}

.code-row {
  display: flex;
  gap: 8px;
  width: 100%;
}
.code-row .el-input {
  flex: 1;
}

@media (max-width: 700px) {
  .credit-box {
    border-left: none;
    padding-left: 0;
  }
}
</style>
