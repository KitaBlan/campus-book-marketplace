<template>
  <div class="profile-view page-container">
    <div class="profile-content">
      <el-tabs v-model="activeTab" type="border-card">
        <!-- Personal Info Tab -->
        <el-tab-pane label="个人信息" name="info">
          <el-form
            ref="infoFormRef"
            :model="infoForm"
            :rules="infoRules"
            label-width="100px"
            class="profile-form"
            v-loading="loading"
          >
            <el-form-item label="头像">
              <div class="avatar-upload">
                <el-avatar :size="80" :src="infoForm.avatar || ''" class="profile-avatar">
                  {{ infoForm.nickname?.charAt(0) || infoForm.username?.charAt(0) || '?' }}
                </el-avatar>
                <el-upload
                  :action="uploadUrl"
                  :headers="uploadHeaders"
                  :show-file-list="false"
                  :on-success="handleAvatarSuccess"
                  :on-error="handleAvatarError"
                  :before-upload="beforeAvatarUpload"
                  class="avatar-uploader"
                >
                  <el-button size="small" type="primary">更换头像</el-button>
                </el-upload>
              </div>
            </el-form-item>

            <el-form-item label="用户名">
              <el-input v-model="infoForm.username" disabled />
            </el-form-item>

            <el-form-item label="昵称" prop="nickname">
              <el-input v-model="infoForm.nickname" placeholder="请输入昵称" />
            </el-form-item>

            <el-form-item label="手机号" prop="phone">
              <el-input v-model="infoForm.phone" placeholder="请输入手机号" />
            </el-form-item>

            <el-form-item label="邮箱" prop="email">
              <el-input v-model="infoForm.email" placeholder="请输入邮箱" />
            </el-form-item>

            <el-form-item label="真实姓名">
              <el-input v-model="infoForm.realName" placeholder="请输入真实姓名（选填）" />
            </el-form-item>

            <el-form-item label="学号">
              <el-input v-model="infoForm.studentId" placeholder="请输入学号（选填）" />
            </el-form-item>

            <el-form-item label="信用评分">
              <div class="credit-display">
                <el-tag :type="creditColor" size="large" class="credit-tag">
                  {{ creditLevelInfo?.label }}
                </el-tag>
                <span class="credit-score">{{ creditScore }}分</span>
              </div>
            </el-form-item>

            <el-form-item>
              <el-button type="primary" @click="saveInfo" :loading="saving">保存修改</el-button>
            </el-form-item>
          </el-form>
        </el-tab-pane>

        <!-- Notifications Tab -->
        <el-tab-pane label="通知" name="notifications">
          <div v-loading="notificationLoading" class="notification-list">
            <div v-if="notifications.length === 0 && !notificationLoading" class="empty-notifications">
              <el-empty description="暂无通知" :image-size="80" />
            </div>
            <div
              v-for="item in notifications"
              :key="item.id"
              class="notification-item"
              :class="{ unread: item.isRead === 0 }"
              @click="handleMarkAsRead(item)"
            >
              <div class="notif-header">
                <el-tag :type="notifTypeTag(item.type)" size="small">{{ item.type || '系统' }}</el-tag>
                <span class="notif-time">{{ formatNotifTime(item.createTime) }}</span>
              </div>
              <p class="notif-title">{{ item.title }}</p>
              <p class="notif-content" v-if="item.content">{{ item.content }}</p>
              <el-badge v-if="item.isRead === 0" is-dot class="notif-dot" />
            </div>
            <div v-if="notificationTotal > notificationPageSize" class="notif-pagination">
              <el-pagination
                v-model:current-page="notificationPage"
                :page-size="notificationPageSize"
                :total="notificationTotal"
                layout="prev, pager, next"
                small
                @current-change="onNotificationPageChange"
              />
            </div>
          </div>
        </el-tab-pane>

        <!-- Change Password Tab -->
        <el-tab-pane label="修改密码" name="password">
          <el-form
            ref="passwordFormRef"
            :model="passwordForm"
            :rules="passwordRules"
            label-width="140px"
            class="password-form"
          >
            <el-form-item label="原密码" prop="oldPassword">
              <el-input
                v-model="passwordForm.oldPassword"
                type="password"
                show-password
                placeholder="请输入原密码"
                style="max-width: 360px"
              />
            </el-form-item>

            <el-form-item label="新密码" prop="newPassword">
              <el-input
                v-model="passwordForm.newPassword"
                type="password"
                show-password
                placeholder="至少8位"
                style="max-width: 360px"
              />
            </el-form-item>

            <el-form-item label="确认新密码" prop="confirmPassword">
              <el-input
                v-model="passwordForm.confirmPassword"
                type="password"
                show-password
                placeholder="再次输入新密码"
                style="max-width: 360px"
              />
            </el-form-item>

            <el-form-item>
              <el-button type="primary" @click="changePassword" :loading="changingPwd">修改密码</el-button>
            </el-form-item>
          </el-form>
        </el-tab-pane>

        <!-- Address Tab -->
        <el-tab-pane v-if="!userStore.isAdmin" label="收货地址" name="address">
          <div v-loading="addressLoading">
            <div v-if="addresses.length === 0 && !addressLoading" style="padding: 40px 0;">
              <el-empty description="暂无收货地址" :image-size="80" />
            </div>
            <div v-for="addr in addresses" :key="addr.id" class="address-item">
              <div class="addr-info">
                <el-tag v-if="addr.isDefault === 1" size="small" type="primary" style="margin-right: 8px;">默认</el-tag>
                <span class="addr-name">{{ addr.receiverName }}</span>
                <span class="addr-phone">{{ addr.phone }}</span>
                <br>
                <span class="addr-detail">{{ addr.province }}{{ addr.city }}{{ addr.district }} {{ addr.detail }}</span>
              </div>
              <div class="addr-actions">
                <el-button size="small" text type="primary" @click="editAddress(addr)">编辑</el-button>
                <el-button size="small" text type="danger" @click="deleteAddressHandler(addr.id)">删除</el-button>
                <el-button v-if="addr.isDefault !== 1" size="small" text @click="setDefaultAddr(addr.id)">设为默认</el-button>
              </div>
            </div>
            <el-button type="primary" style="margin-top: 16px;" @click="openAddressDialog()">新增地址</el-button>
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>

    <!-- Address Dialog -->
    <el-dialog v-model="addrDialog.visible" :title="addrDialog.isEdit ? '编辑地址' : '新增地址'" width="500px">
      <el-form :model="addrDialog.form" label-width="80px">
        <el-form-item label="收货人"><el-input v-model="addrDialog.form.receiverName" placeholder="请输入收货人姓名" /></el-form-item>
        <el-form-item label="手机号"><el-input v-model="addrDialog.form.phone" placeholder="请输入手机号" /></el-form-item>
        <el-form-item label="省份"><el-input v-model="addrDialog.form.province" placeholder="省份" /></el-form-item>
        <el-form-item label="城市"><el-input v-model="addrDialog.form.city" placeholder="城市" /></el-form-item>
        <el-form-item label="区/县"><el-input v-model="addrDialog.form.district" placeholder="区/县" /></el-form-item>
        <el-form-item label="详细地址"><el-input v-model="addrDialog.form.detail" placeholder="请输入详细地址" /></el-form-item>
        <el-form-item label="设为默认">
          <el-switch v-model="addrDialog.form.isDefault" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addrDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="addrDialog.submitting" @click="saveAddress">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { changePassword as changePwdApi } from '@/api/user'
import { getNotifications, markAsRead } from '@/api/notification'
import { getAddresses, createAddress, updateAddress, deleteAddress, setDefaultAddress } from '@/api/address'

const route = useRoute()
const userStore = useUserStore()

const activeTab = ref('info')

// Watch for tab query parameter
watch(() => route.query.tab, (tab) => {
  if (tab === 'notifications') {
    activeTab.value = 'notifications'
    fetchNotificationList()
  }
})
const infoFormRef = ref(null)
const passwordFormRef = ref(null)
const loading = ref(false)
const saving = ref(false)
const changingPwd = ref(false)

const uploadUrl = '/api/file/upload'
const uploadHeaders = computed(() => ({
  Authorization: `Bearer ${localStorage.getItem('token')}`
}))

const creditScore = computed(() => userStore.userInfo?.creditScore ?? 0)
const creditLevelInfo = computed(() => userStore.creditLevel)
const creditColor = computed(() => userStore.creditLevel?.color || '#909399')

const infoForm = reactive({
  username: '',
  nickname: '',
  phone: '',
  email: '',
  avatar: '',
  realName: '',
  studentId: ''
})

const infoRules = {
  nickname: [
    { max: 20, message: '昵称不能超过20个字符', trigger: 'blur' }
  ],
  phone: [
    { pattern: /^1[3-9]\d{9}$/, message: '请输入正确的手机号', trigger: 'blur' }
  ],
  email: [
    { type: 'email', message: '请输入正确的邮箱地址', trigger: 'blur' }
  ]
}

const passwordForm = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: ''
})

const passwordRules = {
  oldPassword: [
    { required: true, message: '请输入原密码', trigger: 'blur' }
  ],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 8, message: '密码长度不能少于8位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请确认新密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== passwordForm.newPassword) {
          callback(new Error('两次输入密码不一致'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ]
}

// Notification state
const notifications = ref([])
const notificationLoading = ref(false)
const notificationPage = ref(1)
const notificationPageSize = ref(10)
const notificationTotal = ref(0)

onMounted(async () => {
  loading.value = true
  try {
    await userStore.fetchProfile()
    const info = userStore.userInfo
    if (info) {
      infoForm.username = info.username || ''
      infoForm.nickname = info.nickname || ''
      infoForm.phone = info.phone || ''
      infoForm.email = info.email || ''
      infoForm.avatar = info.avatar || ''
      infoForm.realName = info.realName || ''
      infoForm.studentId = info.studentId || ''
    }
  } catch {
    ElMessage.error('获取个人信息失败')
  } finally {
    loading.value = false
  }

  // Auto-switch tab from query
  if (route.query.tab === 'notifications') {
    activeTab.value = 'notifications'
    fetchNotificationList()
  }
})

async function fetchNotificationList() {
  notificationLoading.value = true
  try {
    const res = await getNotifications({ page: notificationPage.value, pageSize: notificationPageSize.value })
    const data = res.data
    if (data.records) {
      notifications.value = data.records
      notificationTotal.value = data.total || 0
    } else if (Array.isArray(data)) {
      notifications.value = data
      notificationTotal.value = data.length
    } else {
      notifications.value = []
      notificationTotal.value = 0
    }
  } catch {
    notifications.value = []
    notificationTotal.value = 0
  } finally {
    notificationLoading.value = false
  }
}

async function handleMarkAsRead(notification) {
  if (notification.isRead === 1) return
  try {
    await markAsRead(notification.id)
    notification.isRead = 1
    ElMessage.success('已标记为已读')
  } catch {
    ElMessage.error('操作失败')
  }
}

function onNotificationPageChange(newPage) {
  notificationPage.value = newPage
  fetchNotificationList()
}

function notifTypeTag(type) {
  const map = { order: 'warning', review: 'success', system: 'info', chat: '' }
  return map[type] || 'info'
}

function formatNotifTime(dateStr) {
  if (!dateStr) return ''
  return new Date(dateStr).toLocaleString('zh-CN')
}

async function saveInfo() {
  const valid = await infoFormRef.value.validate().catch(() => false)
  if (!valid) return

  saving.value = true
  try {
    await userStore.updateProfile({
      nickname: infoForm.nickname,
      phone: infoForm.phone,
      email: infoForm.email,
      avatar: infoForm.avatar,
      realName: infoForm.realName,
      studentId: infoForm.studentId
    })
    ElMessage.success('保存成功')
  } catch {
    ElMessage.error('保存失败')
  } finally {
    saving.value = false
  }
}

async function changePassword() {
  const valid = await passwordFormRef.value.validate().catch(() => false)
  if (!valid) return

  changingPwd.value = true
  try {
    await changePwdApi({
      oldPassword: passwordForm.oldPassword,
      newPassword: passwordForm.newPassword
    })
    ElMessage.success('密码修改成功')
    passwordForm.oldPassword = ''
    passwordForm.newPassword = ''
    passwordForm.confirmPassword = ''
  } catch {
    // Error handled by interceptor
  } finally {
    changingPwd.value = false
  }
}

function handleAvatarSuccess(response) {
  if (response.code === 200) {
    infoForm.avatar = response.data?.url || ''
    ElMessage.success('头像上传成功')
  } else {
    ElMessage.error(response.message || '上传失败')
  }
}

function handleAvatarError() {
  ElMessage.error('头像上传失败')
}

function beforeAvatarUpload(file) {
  const isImage = file.type.startsWith('image/')
  const isLt2M = file.size / 1024 / 1024 < 2

  if (!isImage) {
    ElMessage.error('只能上传图片文件')
    return false
  }
  if (!isLt2M) {
    ElMessage.error('图片大小不能超过 2MB')
    return false
  }
  return true
}

// Address management
const addresses = ref([])
const addressLoading = ref(false)
const addrDialog = reactive({
  visible: false, isEdit: false, submitting: false,
  form: { id: null, receiverName: '', phone: '', province: '', city: '', district: '', detail: '', isDefault: 0 }
})

watch(() => activeTab.value, (tab) => { if (tab === 'address') fetchAddresses() })

async function fetchAddresses() {
  addressLoading.value = true
  try { const res = await getAddresses(); addresses.value = res.data || [] } catch { addresses.value = [] }
  finally { addressLoading.value = false }
}

function openAddressDialog() {
  addrDialog.isEdit = false
  addrDialog.form = { id: null, receiverName: '', phone: '', province: '', city: '', district: '', detail: '', isDefault: 0 }
  addrDialog.visible = true
}

function editAddress(addr) {
  addrDialog.isEdit = true
  addrDialog.form = { ...addr }
  addrDialog.visible = true
}

async function saveAddress() {
  addrDialog.submitting = true
  try {
    if (addrDialog.isEdit) {
      await updateAddress(addrDialog.form.id, addrDialog.form)
    } else {
      await createAddress(addrDialog.form)
    }
    ElMessage.success(addrDialog.isEdit ? '修改成功' : '添加成功')
    addrDialog.visible = false
    fetchAddresses()
  } catch { ElMessage.error('操作失败') }
  finally { addrDialog.submitting = false }
}

async function deleteAddressHandler(id) {
  try {
    await deleteAddress(id)
    ElMessage.success('已删除')
    fetchAddresses()
  } catch { ElMessage.error('删除失败') }
}

async function setDefaultAddr(id) {
  try {
    await setDefaultAddress(id)
    ElMessage.success('已设为默认地址')
    fetchAddresses()
  } catch { ElMessage.error('操作失败') }
}
</script>

<style scoped lang="scss">
.profile-view {
  max-width: 720px;
  margin: 0 auto;
  padding-top: 16px;
}

.profile-form,
.password-form {
  max-width: 500px;
}

.avatar-upload {
  display: flex;
  align-items: center;
  gap: 16px;
}

.profile-avatar {
  flex-shrink: 0;
}

.credit-display {
  display: flex;
  align-items: center;
  gap: 12px;
}

.credit-tag {
  font-size: 14px;
}

.credit-score {
  font-size: 16px;
  font-weight: 600;
  color: var(--text-primary);
}

.notification-list {
  max-width: 600px;
}

.notification-item {
  padding: 14px 16px;
  border-bottom: 1px solid var(--border-color);
  cursor: pointer;
  position: relative;
  transition: background 0.15s;

  &:hover {
    background: #f5f7fa;
  }

  &.unread {
    background: #ecf5ff;
  }
}

.notif-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
}

.notif-time {
  font-size: 12px;
  color: var(--text-placeholder);
}

.notif-title {
  font-size: 14px;
  font-weight: 500;
  margin-bottom: 4px;
}

.notif-content {
  font-size: 13px;
  color: var(--text-secondary);
  margin: 0;
  white-space: pre-wrap;
  word-break: break-all;
}

.notif-dot {
  position: absolute;
  right: 16px;
  top: 14px;
}

.notif-pagination {
  display: flex;
  justify-content: center;
  margin-top: 16px;
}

.empty-notifications {
  padding: 40px 0;
}
.address-item { display: flex; justify-content: space-between; align-items: center; padding: 12px 0; border-bottom: 1px solid #f0f0f0; }
.addr-info { flex: 1; line-height: 1.8; }
.addr-name { font-weight: 600; margin-right: 8px; }
.addr-phone { color: #666; }
.addr-detail { color: #888; font-size: 13px; }
.addr-actions { display: flex; gap: 4px; flex-shrink: 0; }
</style>
