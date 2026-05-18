<template>
  <div class="main-layout">
    <el-header class="main-header">
      <div class="header-inner">
        <router-link to="/" class="logo">
          <span class="logo-icon">&#128218;</span>
          <span class="logo-text">校园二手书交易</span>
        </router-link>

        <div class="header-nav hide-mobile">
          <router-link to="/" class="nav-item">首页</router-link>
          <router-link v-if="userStore.isLoggedIn && !userStore.isAdmin" to="/book/publish" class="nav-item">发布书籍</router-link>
          <router-link v-if="userStore.isLoggedIn && !userStore.isAdmin" to="/cart" class="nav-item">购物车</router-link>
          <router-link v-if="userStore.isLoggedIn && !userStore.isAdmin" to="/orders" class="nav-item">订单</router-link>
        </div>

        <div class="header-search">
          <el-input
            v-model="searchKeyword"
            placeholder="搜索书籍..."
            clearable
            size="default"
            class="search-input"
            @keyup.enter="doSearch"
          >
            <template #prefix>
              <el-icon><Search /></el-icon>
            </template>
          </el-input>
          <el-button type="primary" @click="doSearch" :icon="Search" class="search-btn">搜索</el-button>
        </div>

        <div class="header-actions">
          <template v-if="userStore.isLoggedIn">
            <el-badge :value="unreadCount" :hidden="unreadCount === 0" class="action-item">
              <el-button :icon="Bell" circle @click="goToNotifications" />
            </el-badge>
            <el-badge :value="chatStore.unreadCount" :hidden="chatStore.unreadCount === 0" class="action-item">
              <router-link to="/chat">
                <el-button :icon="ChatDotSquare" circle />
              </router-link>
            </el-badge>
            <el-dropdown trigger="click" @command="handleUserCommand">
              <span class="user-dropdown">
                <el-avatar :size="32" :src="userStore.userInfo?.avatar || ''">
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
            <el-button @click="$router.push('/login')">登录</el-button>
            <el-button type="primary" @click="$router.push('/register')">注册</el-button>
          </template>
        </div>
      </div>
    </el-header>

    <main class="main-content">
      <router-view />
    </main>

    <el-footer class="main-footer">
      <div class="footer-inner">
        <p>&copy; 2024 校园二手书籍交易交流平台 - 版权所有</p>
        <p class="footer-links">
          <router-link to="/">首页</router-link>
          <span class="divider">|</span>
          <a href="#">关于我们</a>
          <span class="divider">|</span>
          <a href="#">帮助中心</a>
        </p>
      </div>
    </el-footer>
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

// Global WebSocket connection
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
    case 'profile':
      router.push('/user/profile')
      break
    case 'myBooks':
      router.push('/user/books')
      break
    case 'myFavorites':
      router.push('/user/favorites')
      break
    case 'admin':
      router.push('/admin')
      break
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
  background: #fff;
  border-bottom: 1px solid var(--border-color);
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06);
  padding: 0;
  height: auto !important;
  position: sticky;
  top: 0;
  z-index: 1000;
}

.header-inner {
  max-width: 1200px;
  margin: 0 auto;
  display: flex;
  align-items: center;
  padding: 10px 16px;
  gap: 16px;
  flex-wrap: wrap;
}

.logo {
  display: flex;
  align-items: center;
  gap: 6px;
  text-decoration: none;
  flex-shrink: 0;
}

.logo-icon {
  font-size: 28px;
}

.logo-text {
  font-size: 20px;
  font-weight: 700;
  color: var(--primary-color);
  white-space: nowrap;
}

.header-nav {
  display: flex;
  gap: 8px;
}

.nav-item {
  padding: 6px 14px;
  color: var(--text-regular);
  font-size: 14px;
  border-radius: 4px;
  transition: all 0.2s;
  text-decoration: none;

  &:hover,
  &.router-link-active {
    color: var(--primary-color);
    background: rgba(64, 158, 255, 0.08);
  }
}

.header-search {
  flex: 1;
  display: flex;
  gap: 8px;
  min-width: 200px;
  max-width: 460px;

  .search-input {
    flex: 1;
  }

  .search-btn {
    flex-shrink: 0;
  }
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-shrink: 0;
}

.action-item {
  display: flex;
  align-items: center;
}

.user-dropdown {
  display: flex;
  align-items: center;
  gap: 6px;
  cursor: pointer;
  padding: 4px 8px;
  border-radius: 4px;
  transition: background 0.2s;

  &:hover {
    background: #f5f5f5;
  }

  .username {
    font-size: 14px;
    color: var(--text-regular);
    max-width: 80px;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
}

.main-content {
  flex: 1;
}

.main-footer {
  background: #fff;
  border-top: 1px solid var(--border-color);
  padding: 20px 16px;
  height: auto !important;
}

.footer-inner {
  max-width: 1200px;
  margin: 0 auto;
  text-align: center;
  color: var(--text-secondary);
  font-size: 13px;

  p {
    margin: 4px 0;
  }

  .footer-links {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 8px;
  }

  .divider {
    color: var(--border-color);
  }

  a {
    color: var(--text-secondary);
    text-decoration: none;
    &:hover {
      color: var(--primary-color);
    }
  }
}

@media screen and (max-width: 768px) {
  .header-inner {
    gap: 10px;
  }

  .header-search {
    order: 3;
    max-width: 100%;
    min-width: 100%;
  }

  .logo-text {
    font-size: 16px;
  }
}
</style>
