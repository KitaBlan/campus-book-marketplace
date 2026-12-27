<template>
  <div class="auth-page">
    <section class="auth-side">
      <router-link to="/" class="brand">
        <span class="mark"><el-icon :size="24"><Reading /></el-icon></span>
        <span>{{ t('shell.brand') }}</span>
      </router-link>
      <div class="side-copy">
        <h1 class="serif">{{ t('auth.registerSideTitle1') }}<br />{{ t('auth.registerSideTitle2') }}</h1>
        <p>{{ t('auth.registerSideDesc') }}</p>
        <ul>
          <li><el-icon><CircleCheck /></el-icon>{{ t('auth.registerFeature1') }}</li>
          <li><el-icon><CircleCheck /></el-icon>{{ t('auth.registerFeature2') }}</li>
          <li><el-icon><CircleCheck /></el-icon>{{ t('auth.registerFeature3') }}</li>
        </ul>
      </div>
      <div class="side-foot">{{ t('footer.school') }}</div>
    </section>

    <section class="auth-main">
      <div class="form-card">
        <h2>{{ t('auth.createAccount') }}</h2>
        <p class="tip">{{ t('auth.registerTip') }}</p>
        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="submit">
          <el-form-item :label="t('auth.username')" prop="username">
            <el-input v-model="form.username" size="large" :placeholder="t('auth.usernameRule')" clearable />
          </el-form-item>
          <el-form-item :label="t('auth.nickname')" prop="nickname">
            <el-input v-model="form.nickname" size="large" :placeholder="t('auth.nicknamePlaceholder')" clearable />
          </el-form-item>
          <el-form-item :label="t('auth.password')" prop="password">
            <el-input v-model="form.password" size="large" type="password" show-password
              :placeholder="t('auth.passwordHint')" />
          </el-form-item>
          <el-form-item :label="t('auth.confirmPassword')" prop="confirm">
            <el-input v-model="form.confirm" size="large" type="password" show-password :placeholder="t('auth.confirmPlaceholder')" />
          </el-form-item>
          <el-form-item :label="t('profile.phone')" prop="phone">
            <el-input v-model="form.phone" size="large" maxlength="11" :placeholder="t('auth.phonePlaceholder')" clearable />
          </el-form-item>
          <el-form-item :label="t('profile.smsCode')" prop="smsCode">
            <div class="code-row">
              <el-input v-model="form.smsCode" size="large" maxlength="6" :placeholder="t('profile.smsCodePlaceholder')" />
              <el-button :disabled="countdown > 0" :loading="sending" @click="sendCode">
                {{ countdown > 0 ? t('profile.resendIn', { seconds: countdown }) : t('profile.sendCode') }}
              </el-button>
            </div>
          </el-form-item>
          <el-form-item :label="t('auth.emailOptional')" prop="email">
            <el-input v-model="form.email" size="large" placeholder="example@campus.edu.cn" clearable />
          </el-form-item>
          <el-checkbox v-model="agree" class="agree">{{ t('auth.agreeRules') }}</el-checkbox>
          <el-button type="primary" size="large" class="submit" :loading="loading" @click="submit">{{ t('auth.registerBtn') }}</el-button>
        </el-form>
        <div class="switch">{{ t('auth.hasAccount') }}<router-link to="/login">{{ t('auth.backToLogin') }}</router-link></div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import api from '@/api'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const { t } = useI18n()
const store = useUserStore()
const formRef = ref()
const loading = ref(false)
const sending = ref(false)
const countdown = ref(0)
let timer = null
const agree = ref(false)
const form = reactive({ username: '', nickname: '', password: '', confirm: '', phone: '', smsCode: '', email: '' })

const rules = computed(() => ({
  username: [
    { required: true, message: t('auth.usernameRequired'), trigger: 'blur' },
    { pattern: /^[a-zA-Z0-9_]{4,20}$/, message: t('auth.usernameRule'), trigger: 'blur' }
  ],
  password: [
    { required: true, message: t('auth.passwordRequired'), trigger: 'blur' },
    { pattern: /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).{8,20}$/, message: t('auth.passwordRule'), trigger: 'blur' }
  ],
  confirm: [
    { required: true, message: t('auth.confirmRequired'), trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== form.password) callback(new Error(t('auth.passwordMismatch')))
        else callback()
      },
      trigger: 'blur'
    }
  ],
  phone: [
    { required: true, message: t('profile.phoneRequired'), trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: t('auth.phoneInvalid'), trigger: 'blur' }
  ],
  smsCode: [
    { required: true, message: t('profile.codeRequired'), trigger: 'blur' },
    { pattern: /^\d{6}$/, message: t('profile.codeInvalid'), trigger: 'blur' }
  ],
  email: [{ type: 'email', message: t('auth.emailInvalid'), trigger: 'blur' }]
}))

async function sendCode() {
  if (!/^1[3-9]\d{9}$/.test(form.phone)) {
    ElMessage.warning(t('auth.phoneInvalid'))
    return
  }
  sending.value = true
  try {
    await api.sendSms({ phone: form.phone, scene: 'register' })
    ElMessage.success(t('profile.codeSent'))
    countdown.value = 60
    clearInterval(timer)
    timer = setInterval(() => {
      countdown.value -= 1
      if (countdown.value <= 0) clearInterval(timer)
    }, 1000)
  } finally {
    sending.value = false
  }
}

onBeforeUnmount(() => clearInterval(timer))

async function submit() {
  if (!agree.value) {
    ElMessage.warning(t('auth.agreeRequired'))
    return
  }
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    loading.value = true
    try {
      await store.register({
        username: form.username,
        nickname: form.nickname,
        password: form.password,
        phone: form.phone,
        smsCode: form.smsCode,
        email: form.email,
        acceptTerms: agree.value
      })
      ElMessage.success(t('auth.registerSuccess'))
      router.push('/')
    } finally {
      loading.value = false
    }
  })
}
</script>

<style scoped src="@/styles/auth.css"></style>
<style scoped>
.code-row {
  display: flex;
  gap: 8px;
  width: 100%;
}
.code-row .el-input {
  flex: 1;
}
</style>
