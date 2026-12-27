<template>
  <el-config-provider :locale="elementLocale">
    <div class="app-shell">
      <AppHeader v-if="showChrome" />
      <main :class="{ 'with-header': showChrome }">
        <router-view v-slot="{ Component }">
          <transition name="fade" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </main>
      <AppFooter v-if="showChrome" />

      <el-dialog v-model="popupVisible" :title="popup?.title" width="460px" align-center class="notice-dialog">
        <p class="notice-content">{{ popup?.content }}</p>
        <template #footer>
          <el-button type="primary" @click="closePopup">{{ t('shell.announcementOk') }}</el-button>
        </template>
      </el-dialog>
    </div>
  </el-config-provider>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import AppHeader from '@/components/AppHeader.vue'
import AppFooter from '@/components/AppFooter.vue'
import api from '@/api'
import { useUserStore } from '@/stores/user'
import { elementLocaleOf } from '@/i18n'

const route = useRoute()
const router = useRouter()
const store = useUserStore()
const { t, locale } = useI18n()
const popupVisible = ref(false)
const popup = ref(null)
const popupChecked = ref(false)

const elementLocale = computed(() => elementLocaleOf(locale.value))
const showChrome = computed(() => !['login', 'register'].includes(route.name) && !route.path.startsWith('/admin'))

async function maybeShowPopup() {
  await router.isReady()
  if (popupChecked.value || !store.isLogin || route.path !== '/') return
  popupChecked.value = true
  try {
    const list = await api.announcements('popup')
    const item = list?.[0]
    if (item && sessionStorage.getItem('bm_popup_' + item.id) !== '1') {
      popup.value = item
      popupVisible.value = true
    }
  } catch (e) {
    /* 公告加载失败不影响页面 */
  }
}

watch(() => route.path, (path) => {
  if (path === '/') maybeShowPopup()
}, { immediate: true })

watch(locale, () => {
  const key = route.meta?.titleKey
  const site = t('shell.officialName')
  document.title = key ? `${t(key)} · ${site}` : site
})

function closePopup() {
  if (popup.value) sessionStorage.setItem('bm_popup_' + popup.value.id, '1')
  popupVisible.value = false
}
</script>

<style scoped>
.app-shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

main {
  flex: 1;
}

main.with-header {
  padding-top: 72px;
}

.notice-content {
  line-height: 1.9;
  color: #3c4a52;
  white-space: pre-wrap;
}
</style>
