<template>
  <div class="auth-page">
    <section class="auth-side">
      <router-link to="/" class="brand">
        <span class="mark"><el-icon :size="24"><Reading /></el-icon></span>
        <span>{{ t('shell.brand') }}</span>
      </router-link>
      <div class="side-copy">
        <h1 class="serif">{{ t('auth.loginSideTitle1') }}<br />{{ t('auth.loginSideTitle2') }}</h1>
        <p>{{ t('auth.loginSideDesc') }}</p>
        <ul>
          <li><el-icon><CircleCheck /></el-icon>{{ t('auth.loginFeature1') }}</li>
          <li><el-icon><CircleCheck /></el-icon>{{ t('auth.loginFeature2') }}</li>
          <li><el-icon><CircleCheck /></el-icon>{{ t('auth.loginFeature3') }}</li>
        </ul>
      </div>
      <div class="side-foot">{{ t('footer.school') }}</div>
    </section>

    <section class="auth-main">
      <div class="form-card">
        <h2>{{ t('auth.welcomeBack') }}</h2>
        <p class="tip">{{ t('auth.loginTip') }}</p>
        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="submit">
          <el-form-item :label="t('auth.username')" prop="username">
            <el-input v-model="form.username" size="large" :placeholder="t('auth.usernamePlaceholder')" :prefix-icon="User" clearable />
          </el-form-item>
          <el-form-item :label="t('auth.password')" prop="password">
            <el-input v-model="form.password" size="large" type="password" show-password :placeholder="t('auth.passwordPlaceholder')"
              :prefix-icon="Lock" @keyup.enter="submit" />
          </el-form-item>
          <el-button type="primary" size="large" class="submit" :loading="loading" @click="submit">{{ t('auth.loginBtn') }}</el-button>
        </el-form>
        <div class="switch">
          {{ t('auth.noAccount') }}<router-link to="/register">{{ t('auth.registerNow') }}</router-link>
        </div>
        <div class="demo">
          <p>{{ t('auth.demoTitle') }}</p>
          <div class="demo-chips">
            <button @click="fill('xiaoming', 'Student@123')">{{ t('auth.demoStudent') }}</button>
            <button @click="fill('admin', 'Admin@123456')">{{ t('auth.demoAdmin') }}</button>
          </div>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const route = useRoute()
const { t } = useI18n()
const store = useUserStore()
const formRef = ref()
const loading = ref(false)
const form = reactive({ username: '', password: '' })
const rules = computed(() => ({
  username: [{ required: true, message: t('auth.usernameRequired'), trigger: 'blur' }],
  password: [{ required: true, message: t('auth.passwordRequired'), trigger: 'blur' }]
}))

function fill(username, password) {
  form.username = username
  form.password = password
}

async function submit() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    loading.value = true
    try {
      const data = await store.login({ ...form })
      ElMessage.success(t('auth.loginSuccess', { name: data.user.nickname || data.user.username }))
      const redirect = route.query.redirect
      if (redirect) {
        router.push(String(redirect))
      } else {
        router.push(data.user.role === 'ADMIN' ? '/admin' : '/')
      }
    } catch (e) {
      /* 错误提示已由拦截器处理 */
    } finally {
      loading.value = false
    }
  })
}
</script>

<style scoped src="@/styles/auth.css"></style>
