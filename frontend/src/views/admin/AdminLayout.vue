<template>
  <div class="admin-shell">
    <aside class="sidebar" :class="{ collapsed }">
      <div class="brand">
        <span class="mark"><el-icon :size="20"><Reading /></el-icon></span>
        <div v-if="!collapsed" class="brand-text">
          <strong>{{ t('shell.brand') }}</strong>
          <em>{{ t('admin.layout.brandSuffix') }}</em>
        </div>
      </div>
      <el-menu :default-active="route.path" :collapse="collapsed" router class="menu" background-color="transparent"
        text-color="#c7d6d1" active-text-color="#ffffff">
        <el-menu-item v-for="item in menus" :key="item.path" :index="item.path">
          <el-icon><component :is="item.icon" /></el-icon>
          <template #title>{{ item.label }}</template>
        </el-menu-item>
      </el-menu>
      <div class="sidebar-foot" v-if="!collapsed">
        <router-link to="/">← {{ t('admin.layout.backToSite') }}</router-link>
      </div>
    </aside>

    <section class="main">
      <header class="topbar">
        <div class="left">
          <el-button text class="collapse-btn" @click="collapsed = !collapsed">
            <el-icon :size="18"><Fold v-if="!collapsed" /><Expand v-else /></el-icon>
          </el-button>
          <div>
            <h2>{{ pageTitle }}</h2>
            <span>{{ t('admin.layout.subtitle') }}</span>
          </div>
        </div>
        <div class="right">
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
          <el-tag type="warning" effect="plain" size="small">{{ t('admin.layout.roleAdmin') }}</el-tag>
          <span class="admin-name">{{ store.nickname }}</span>
          <el-button text @click="logout">{{ t('admin.layout.logout') }}</el-button>
        </div>
      </header>
      <div class="content">
        <router-view />
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { LOCALES, setLocale } from '@/i18n'

const route = useRoute()
const router = useRouter()
const { t, locale } = useI18n()
const store = useUserStore()
const collapsed = ref(false)
const locales = LOCALES

const currentLabel = computed(() => (LOCALES.find((item) => item.code === locale.value) || LOCALES[0]).label)
const pageTitle = computed(() => (route.meta?.titleKey ? t(route.meta.titleKey) : t('admin.layout.title')))

const menus = computed(() => [
  { path: '/admin/dashboard', label: t('route.admin.dashboard'), icon: 'DataLine' },
  { path: '/admin/users', label: t('route.admin.users'), icon: 'User' },
  { path: '/admin/books', label: t('route.admin.books'), icon: 'DocumentChecked' },
  { path: '/admin/orders', label: t('route.admin.orders'), icon: 'Tickets' },
  { path: '/admin/after-sales', label: t('route.admin.afterSales'), icon: 'ScaleToOriginal' },
  { path: '/admin/reviews', label: t('route.admin.reviews'), icon: 'ChatDotSquare' },
  { path: '/admin/moderation', label: t('route.admin.moderation'), icon: 'Picture' },
  { path: '/admin/reports', label: t('route.admin.reports'), icon: 'Flag' },
  { path: '/admin/sensitive-words', label: t('route.admin.sensitiveWords'), icon: 'Key' },
  { path: '/admin/categories', label: t('route.admin.categories'), icon: 'Menu' },
  { path: '/admin/announcements', label: t('route.admin.announcements'), icon: 'Bell' },
  { path: '/admin/feedback', label: t('route.admin.feedback'), icon: 'ChatLineSquare' },
  { path: '/admin/logs', label: t('route.admin.logs'), icon: 'List' }
])

function changeLocale(code) {
  setLocale(code)
}

function logout() {
  store.logout()
  ElMessage.success(t('shell.logoutSuccess'))
  router.push('/login')
}
</script>

<style scoped>
.admin-shell {
  display: flex;
  min-height: 100vh;
  background: #f4f2ec;
}

.sidebar {
  width: 232px;
  background: linear-gradient(170deg, #1c3731, #264b43 60%, #2f6b5e);
  color: #c7d6d1;
  display: flex;
  flex-direction: column;
  transition: width 0.25s ease;
  position: sticky;
  top: 0;
  height: 100vh;
  flex-shrink: 0;
}

.sidebar.collapsed {
  width: 72px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 20px 18px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
}

.mark {
  width: 38px;
  height: 38px;
  border-radius: 11px;
  background: rgba(255, 255, 255, 0.12);
  color: #e8c37a;
  display: grid;
  place-items: center;
  flex-shrink: 0;
}

.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
}

.brand-text strong {
  color: #fff;
  font-size: 13.5px;
  letter-spacing: 0.5px;
  white-space: nowrap;
}

.brand-text em {
  font-style: normal;
  font-size: 10px;
  color: #9fb8b1;
  letter-spacing: 1px;
}

.menu {
  border-right: none;
  flex: 1;
  padding: 12px 8px;
}

.menu :deep(.el-menu-item) {
  border-radius: 10px;
  margin-bottom: 4px;
  height: 44px;
}

.menu :deep(.el-menu-item:hover) {
  background: rgba(255, 255, 255, 0.08);
}

.menu :deep(.el-menu-item.is-active) {
  background: rgba(232, 195, 122, 0.18);
  color: #f0d9a4 !important;
}

.sidebar-foot {
  padding: 16px 18px;
  font-size: 12px;
  color: #8fa9a1;
  border-top: 1px solid rgba(255, 255, 255, 0.08);
}

.sidebar-foot a:hover {
  color: #e8c37a;
}

.main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.topbar {
  height: 72px;
  background: #fff;
  border-bottom: 1px solid var(--line);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 24px;
  gap: 16px;
  position: sticky;
  top: 0;
  z-index: 10;
}

.topbar .left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.topbar h2 {
  font-size: 19px;
  margin: 0;
}

.topbar .left span {
  font-size: 11px;
  color: var(--muted);
}

.topbar .right {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 13px;
}

.admin-name {
  font-weight: 600;
}

.lang-chip {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 5px 10px;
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

.content {
  padding: 24px;
  flex: 1;
}
</style>
