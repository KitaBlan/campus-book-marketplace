<template>
  <header class="app-header">
    <div class="header-inner">
      <router-link to="/" class="logo">
        <span class="logo-mark"><el-icon :size="22"><Reading /></el-icon></span>
        <span class="logo-text">
          <strong>{{ t('shell.brand') }}</strong>
          <em>{{ t('shell.slogan') }}</em>
        </span>
      </router-link>

      <nav class="nav">
        <router-link to="/" :class="{ active: route.path === '/' }">{{ t('nav.home') }}</router-link>
        <router-link to="/books" :class="{ active: route.path.startsWith('/books') || route.path.startsWith('/book/') }">{{ t('nav.books') }}</router-link>
        <router-link v-if="store.isLogin" to="/my-books" :class="{ active: route.path === '/my-books' }">{{ t('nav.myBooks') }}</router-link>
        <router-link v-if="store.isAdmin" to="/admin" class="admin-link">{{ t('nav.admin') }}</router-link>
      </nav>

      <div class="search">
        <el-input v-model="keyword" :placeholder="t('nav.searchPlaceholder')" clearable @keyup.enter="doSearch">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-button type="primary" @click="doSearch">{{ t('common.search') }}</el-button>
      </div>

      <div class="actions">
        <el-button class="publish-btn" type="warning" @click="go('/publish')">
          <el-icon><Plus /></el-icon> {{ t('nav.publish') }}
        </el-button>

        <el-dropdown trigger="click" @command="changeLocale" class="lang-switch">
          <span class="lang-chip" :title="t('nav.language')">
            <el-icon><Location /></el-icon>
            <span>{{ currentLabel }}</span>
            <el-icon><ArrowDown /></el-icon>
          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item
                v-for="item in locales"
                :key="item.code"
                :command="item.code"
                :class="{ 'is-active-locale': item.code === locale }"
              >
                {{ item.label }}
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>

        <template v-if="store.isLogin">
          <el-tooltip :content="t('nav.cart')" placement="bottom">
            <el-badge :value="cartCount" :hidden="!cartCount" :max="99">
              <el-button class="icon-btn" circle @click="go('/cart')"><el-icon><ShoppingCart /></el-icon></el-button>
            </el-badge>
          </el-tooltip>
          <el-tooltip :content="t('nav.messages')" placement="bottom">
            <el-badge :value="chatCount" :hidden="!chatCount" :max="99">
              <el-button class="icon-btn" circle @click="go('/chat')"><el-icon><ChatDotRound /></el-icon></el-button>
            </el-badge>
          </el-tooltip>
          <el-tooltip :content="t('nav.notifications')" placement="bottom">
            <el-badge :value="noticeCount" :hidden="!noticeCount" :max="99">
              <el-button class="icon-btn" circle @click="go('/notifications')"><el-icon><Bell /></el-icon></el-button>
            </el-badge>
          </el-tooltip>

          <el-dropdown trigger="click" @command="onCommand">
            <div class="user-chip">
              <img v-if="store.user?.avatar" :src="store.user.avatar" alt="" />
              <span v-else class="avatar-fallback">{{ initial }}</span>
              <span class="name">{{ store.nickname }}</span>
              <el-icon><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="/profile"><el-icon><User /></el-icon>{{ t('nav.profile') }}</el-dropdown-item>
                <el-dropdown-item command="/orders"><el-icon><Tickets /></el-icon>{{ t('nav.orders') }}</el-dropdown-item>
                <el-dropdown-item command="/addresses"><el-icon><Location /></el-icon>{{ t('nav.addresses') }}</el-dropdown-item>
                <el-dropdown-item command="/favorites"><el-icon><Star /></el-icon>{{ t('nav.favorites') }}</el-dropdown-item>
                <el-dropdown-item command="/my-books"><el-icon><Notebook /></el-icon>{{ t('nav.myBooks') }}</el-dropdown-item>
                <el-dropdown-item v-if="store.isAdmin" command="/admin" divided><el-icon><Setting /></el-icon>{{ t('nav.admin') }}</el-dropdown-item>
                <el-dropdown-item command="logout" divided><el-icon><SwitchButton /></el-icon>{{ t('nav.logout') }}</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </template>
        <template v-else>
          <el-button text @click="go('/login')">{{ t('nav.login') }}</el-button>
          <el-button type="primary" plain @click="go('/register')">{{ t('nav.register') }}</el-button>
        </template>
      </div>
    </div>
  </header>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import api from '@/api'
import { useUserStore } from '@/stores/user'
import { LOCALES, setLocale } from '@/i18n'

const route = useRoute()
const router = useRouter()
const store = useUserStore()
const { t, locale } = useI18n()
const locales = LOCALES
const keyword = ref(route.query.keyword || '')
const cartCount = ref(0)
const chatCount = ref(0)
const noticeCount = ref(0)
let timer = null

const initial = computed(() => (store.nickname || '同').slice(0, 1))
const currentLabel = computed(() => (LOCALES.find((item) => item.code === locale.value) || LOCALES[0]).label)

function changeLocale(code) {
  setLocale(code)
}

watch(() => route.query.keyword, (v) => { keyword.value = v || '' })

async function refreshCounts() {
  if (!store.isLogin) return
  try {
    const [cart, chat, notice] = await Promise.all([
      api.cartCount(), api.chatUnread(), api.notificationUnread()
    ])
    cartCount.value = cart
    chatCount.value = chat
    noticeCount.value = notice
  } catch (e) {
    /* 忽略轮询错误 */
  }
}

function doSearch() {
  router.push({ path: '/books', query: keyword.value ? { keyword: keyword.value } : {} })
}

function go(path) {
  router.push(path)
}

async function onCommand(command) {
  if (command === 'logout') {
    // 先带 token 完成退出请求，再清理本地登录态，避免请求发出时 token 已被清空
    try {
      await api.logout()
    } catch (e) {
      /* 退出接口失败也继续清理本地登录态 */
    }
    store.logout()
    ElMessage.success(t('shell.logoutSuccess'))
    router.push('/')
    return
  }
  router.push(command)
}

onMounted(() => {
  refreshCounts()
  timer = setInterval(refreshCounts, 30000)
})

onBeforeUnmount(() => clearInterval(timer))

defineExpose({ refreshCounts })
</script>

<style scoped>
.app-header {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  height: 72px;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(12px);
  border-bottom: 1px solid var(--line);
  z-index: 100;
}

.header-inner {
  max-width: 1280px;
  height: 100%;
  margin: 0 auto;
  padding: 0 20px;
  display: flex;
  align-items: center;
  gap: 22px;
}

.logo {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.logo-mark {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  background: linear-gradient(135deg, var(--brand), var(--brand-light));
  color: #fff;
  display: grid;
  place-items: center;
  box-shadow: 0 6px 14px rgba(47, 107, 94, 0.28);
}

.logo-text {
  display: flex;
  flex-direction: column;
  line-height: 1.15;
}

.logo-text strong {
  font-size: 18px;
  letter-spacing: 2px;
}

.logo-text em {
  font-style: normal;
  font-size: 10px;
  color: var(--muted);
  letter-spacing: 0.5px;
}

.nav {
  display: flex;
  gap: 18px;
  font-size: 14px;
  color: #45535c;
  flex-shrink: 0;
}

.nav a {
  padding: 6px 2px;
  border-bottom: 2px solid transparent;
  transition: all 0.2s;
}

.nav a:hover {
  color: var(--brand);
}

.nav a.active {
  color: var(--brand);
  font-weight: 700;
  border-bottom-color: var(--brand);
}

.nav .admin-link {
  color: var(--accent);
  font-weight: 600;
}

.search {
  display: flex;
  gap: 8px;
  flex: 1;
  max-width: 380px;
  margin-left: auto;
}

.search :deep(.el-input__wrapper) {
  border-radius: 999px;
  background: #f5f3ec;
  box-shadow: none;
  padding-left: 14px;
}

.actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.publish-btn {
  border-radius: 999px;
  background: linear-gradient(135deg, #d99a2b, #eab64f);
  border: none;
  color: #3d2b0a;
  font-weight: 700;
}

.icon-btn {
  border-color: var(--line);
  color: #44535c;
}

.lang-chip {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 6px 10px;
  border-radius: 999px;
  border: 1px solid var(--line);
  font-size: 12px;
  color: #44535c;
  cursor: pointer;
  white-space: nowrap;
}

.lang-chip:hover {
  border-color: var(--brand);
  color: var(--brand);
}

.is-active-locale {
  color: var(--brand);
  font-weight: 700;
}

.user-chip {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 10px 4px 4px;
  border-radius: 999px;
  border: 1px solid var(--line);
  cursor: pointer;
  transition: all 0.2s;
}

.user-chip:hover {
  border-color: var(--brand);
  background: var(--brand-soft);
}

.user-chip img,
.avatar-fallback {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  object-fit: cover;
}

.avatar-fallback {
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, var(--brand), var(--brand-light));
  color: #fff;
  font-weight: 700;
}

.user-chip .name {
  font-size: 13px;
  max-width: 90px;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

@media (max-width: 1180px) {
  .nav {
    display: none;
  }
  .search {
    max-width: none;
  }
}

@media (max-width: 860px) {
  .logo-text em,
  .publish-btn span,
  .user-chip .name {
    display: none;
  }
  .search {
    display: none;
  }
  .header-inner {
    gap: 10px;
  }
}
</style>
