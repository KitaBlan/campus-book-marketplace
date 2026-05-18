<template>
  <div class="main-layout">
    <header class="main-header">
      <div class="header-inner">
        <router-link to="/" class="logo">
          <span class="logo-icon">
            <svg viewBox="0 0 24 24" fill="none" xmlns="http://www.w3.org/2000/svg">
              <path d="M4 2h16a2 2 0 012 2v16a2 2 0 01-2 2H4a2 2 0 01-2-2V4a2 2 0 012-2z" fill="url(#g1)" stroke="none"/>
              <path d="M7 7h10M7 11h10M7 15h6" stroke="#fff" stroke-width="1.5" stroke-linecap="round"/>
              <defs><linearGradient id="g1" x1="0%" y1="0%" x2="100%" y2="100%"><stop offset="0%" stop-color="#6366f1"/><stop offset="100%" stop-color="#a855f7"/></linearGradient></defs>
            </svg>
          </span>
          <span class="logo-text">校园二手书交易</span>
        </router-link>

        <nav class="header-nav hide-mobile">
          <router-link to="/" class="nav-item">首页</router-link>
          <router-link v-if="userStore.isLoggedIn && !userStore.isAdmin" to="/book/publish" class="nav-item">发布书籍</router-link>
          <router-link v-if="userStore.isLoggedIn && !userStore.isAdmin" to="/cart" class="nav-item">购物车</router-link>
          <router-link v-if="userStore.isLoggedIn && !userStore.isAdmin" to="/orders" class="nav-item">订单</router-link>
        </nav>

        <div class="header-search">
          <el-input
            v-model="searchKeyword"
            placeholder="搜索书籍名称、作者..."
            clearable
            size="default"
            class="search-input"
            @keyup.enter="doSearch"
          >
            <template #prefix>
              <el-icon><Search /></el-icon>
            </template>
          </el-input>
        </div>

        <div class="header-actions">
          <template v-if="userStore.isLoggedIn">
            <el-badge :value="unreadCount" :hidden="unreadCount === 0" class="action-item">
              <el-button :icon="Bell" circle class="action-btn" @click="goToNotifications" />
            </el-badge>
            <el-badge :value="chatStore.unreadCount" :hidden="chatStore.unreadCount === 0" class="action-item">
              <router-link to="/chat">
                <el-button :icon="ChatDotSquare" circle class="action-btn" />
              </router-link>
            </el-badge>
            <el-dropdown trigger="click" @command="handleUserCommand">
              <span class="user-dropdown">
                <el-avatar :size="34" :src="userStore.userInfo?.avatar || ''">
                  {{ userStore.userInfo?.nickname?.charAt(0) || userStore.userInfo?.username?.charAt(0) }}
                </el-avatar>
                <span class="username">{{ userStore.userInfo?.nickname || userStore.userInfo?.username }}</span>
                <el-icon><ArrowDown /></el-icon>
              </span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                  <el-dropdown-item v-if="!userStore.isAdmin" command="myBooks">我的发布</el-dropdown-item>
                  <el-dropdown-item v-if="!userStore.isAdmin" command="myFavorites">我的收藏</el-dropdown-item>
                  <el-dropdown-item v-if="userStore.isAdmin" command="admin" divided>管理后台</el-dropdown-item>
                  <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
          <template v-else>
            <el-button class="btn-login" @click="$router.push('/login')">登录</el-button>
            <el-button type="primary" @click="$router.push('/register')">注册</el-button>
          </template>
        </div>
      </div>
    </header>

    <main class="main-content">
      <router-view />
    </main>

    <footer class="main-footer">
      <div class="footer-inner">
        <div class="footer-grid">
          <div class="footer-brand">
            <span class="footer-logo">校园二手书籍交易交流平台</span>
            <p class="footer-desc">让每一本旧书找到新的主人，让知识在校园中流动。</p>
          </div>
          <div class="footer-links">
            <h4>快速链接</h4>
            <router-link to="/">首页</router-link>
            <router-link to="/book/publish">发布书籍</router-link>
            <a href="#">帮助中心</a>
          </div>
          <div class="footer-links">
            <h4>关于</h4>
            <a href="#">关于我们</a>
            <a href="#">用户协议</a>
            <a href="#">隐私政策</a>
          </div>
        </div>
        <div class="footer-bottom">
          <p>&copy; 2024 校园二手书籍交易交流平台 - All Rights Reserved</p>
        </div>
      </div>
    </footer>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { Search, Bell, ChatDotSquare, ArrowDown } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import { useChatStore } from '@/stores/chat'
import { getUnreadCount } from '@/api/notification'
import wsManager from '@/utils/websocket'

const router = useRouter()
const userStore = useUserStore()
const chatStore = useChatStore()

const searchKeyword = ref('')
const unreadCount = ref(0)
let notificationTimer = null

function connectWebSocket() {
  if (userStore.token) {
    wsManager.connect(userStore.token)
    wsManager.onMessage((data) => {
      if (chatStore.currentUserId && data.fromId === chatStore.currentUserId) {
        chatStore.appendMessage(data)
      } else {
        chatStore.incrementUnread()
        chatStore.fetchConversations()
      }
    })
  }
}

onMounted(() => {
  if (userStore.isLoggedIn) {
    fetchUnreadCount()
    startNotificationTimer()
    connectWebSocket()
  }
})

onUnmounted(() => {
  stopNotificationTimer()
  wsManager.disconnect()
})

async function fetchUnreadCount() {
  if (!userStore.isLoggedIn) return
  try {
    const res = await getUnreadCount()
    unreadCount.value = res.data || 0
  } catch {
    unreadCount.value = 0
  }
}

function startNotificationTimer() {
  stopNotificationTimer()
  notificationTimer = setInterval(fetchUnreadCount, 30000)
}

function stopNotificationTimer() {
  if (notificationTimer) {
    clearInterval(notificationTimer)
    notificationTimer = null
  }
}

function doSearch() {
  if (searchKeyword.value.trim()) {
    router.push({ path: '/', query: { keyword: searchKeyword.value.trim() } })
  }
}

function handleUserCommand(command) {
  switch (command) {
    case 'profile': router.push('/user/profile'); break
    case 'myBooks': router.push('/user/books'); break
    case 'myFavorites': router.push('/user/favorites'); break
    case 'admin': router.push('/admin'); break
    case 'logout':
      stopNotificationTimer()
      unreadCount.value = 0
      wsManager.disconnect()
      userStore.logout()
      router.push('/')
      break
  }
}

function goToNotifications() {
  router.push('/user/profile?tab=notifications')
}
</script>

<style scoped lang="scss">
.main-layout {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

.main-header {
  background: rgba(255, 255, 255, 0.85);
  backdrop-filter: blur(16px) saturate(180%);
  -webkit-backdrop-filter: blur(16px) saturate(180%);
  border-bottom: 1px solid rgba(226, 232, 240, 0.8);
  padding: 0;
  position: sticky;
  top: 0;
  z-index: 1000;
}

.header-inner {
  max-width: 1200px;
  margin: 0 auto;
  display: flex;
  align-items: center;
  padding: 10px 20px;
  gap: 20px;
}

.logo {
  display: flex;
  align-items: center;
  gap: 8px;
  text-decoration: none;
  flex-shrink: 0;

  .logo-icon {
    width: 32px;
    height: 32px;
    svg { width: 100%; height: 100%; }
  }

  .logo-text {
    font-size: 20px;
    font-weight: 800;
    background: var(--primary-gradient);
    -webkit-background-clip: text;
    -webkit-text-fill-color: transparent;
    background-clip: text;
    white-space: nowrap;
  }
}

.header-nav {
  display: flex;
  gap: 4px;
}

.nav-item {
  padding: 8px 16px;
  color: var(--text-regular);
  font-size: 14px;
  font-weight: 500;
  border-radius: var(--radius-sm);
  transition: all 0.2s;
  text-decoration: none;

  &:hover,
  &.router-link-active {
    color: var(--primary);
    background: rgba(99, 102, 241, 0.08);
  }
}

.header-search {
  flex: 1;
  min-width: 180px;
  max-width: 380px;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.action-item { display: flex; align-items: center; }

.action-btn {
  border: 1px solid var(--border-color) !important;
  transition: all 0.2s;

  &:hover {
    border-color: var(--primary) !important;
    color: var(--primary) !important;
  }
}

.btn-login {
  border-color: var(--border-color);
  color: var(--text-regular);
  font-weight: 500;
  transition: all 0.2s;

  &:hover {
    border-color: var(--primary);
    color: var(--primary);
  }
}

.user-dropdown {
  display: flex;
  align-items: center;
  gap: 6px;
  cursor: pointer;
  padding: 4px 10px;
  border-radius: var(--radius-sm);
  transition: background 0.2s;

  &:hover { background: rgba(99, 102, 241, 0.06); }

  .username {
    font-size: 14px;
    font-weight: 500;
    color: var(--text-regular);
    max-width: 80px;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
}

.main-content { flex: 1; }

.main-footer {
  background: #1e293b;
  color: #cbd5e1;
  padding: 40px 20px 24px;
  margin-top: 60px;
}

.footer-inner {
  max-width: 1200px;
  margin: 0 auto;
}

.footer-grid {
  display: grid;
  grid-template-columns: 2fr 1fr 1fr;
  gap: 40px;
  margin-bottom: 32px;
}

.footer-brand {
  .footer-logo {
    font-size: 18px;
    font-weight: 700;
    color: #fff;
    display: block;
    margin-bottom: 8px;
  }

  .footer-desc {
    font-size: 13px;
    color: #94a3b8;
    line-height: 1.6;
  }
}

.footer-links {
  h4 {
    font-size: 14px;
    font-weight: 600;
    color: #fff;
    margin-bottom: 12px;
  }

  a {
    display: block;
    font-size: 13px;
    color: #94a3b8;
    text-decoration: none;
    margin-bottom: 8px;
    transition: color 0.2s;

    &:hover { color: var(--primary-light); }
  }
}

.footer-bottom {
  border-top: 1px solid rgba(148, 163, 184, 0.15);
  padding-top: 20px;
  text-align: center;
  font-size: 12px;
  color: #64748b;
}

@media screen and (max-width: 768px) {
  .header-inner { gap: 12px; padding: 10px 12px; }

  .header-search {
    order: 3;
    max-width: 100%;
    min-width: 100%;
  }

  .logo-text { font-size: 16px; }

  .footer-grid {
    grid-template-columns: 1fr;
    gap: 24px;
  }
}
</style>
