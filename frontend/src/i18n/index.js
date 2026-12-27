import { createI18n } from 'vue-i18n'
import elementZhCn from 'element-plus/es/locale/lang/zh-cn'
import elementEn from 'element-plus/es/locale/lang/en'
import elementJa from 'element-plus/es/locale/lang/ja'
import elementKo from 'element-plus/es/locale/lang/ko'
import elementEs from 'element-plus/es/locale/lang/es'
import elementFr from 'element-plus/es/locale/lang/fr'
import zhCN from '@/locales/zh-CN'
import en from '@/locales/en'
import ja from '@/locales/ja'
import ko from '@/locales/ko'
import es from '@/locales/es'
import fr from '@/locales/fr'

export const STORAGE_KEY = 'bm_locale'

export const LOCALES = [
  { code: 'zh-CN', label: '简体中文', element: elementZhCn },
  { code: 'en', label: 'English', element: elementEn },
  { code: 'ja', label: '日本語', element: elementJa },
  { code: 'ko', label: '한국어', element: elementKo },
  { code: 'es', label: 'Español', element: elementEs },
  { code: 'fr', label: 'Français', element: elementFr }
]

const messages = { 'zh-CN': zhCN, en, ja, ko, es, fr }

export function resolveInitialLocale() {
  const saved = localStorage.getItem(STORAGE_KEY)
  if (saved && messages[saved]) return saved
  const candidates = navigator.languages?.length ? navigator.languages : [navigator.language || 'zh-CN']
  for (const raw of candidates) {
    const value = String(raw)
    if (messages[value]) return value
    if (/^zh/i.test(value)) return 'zh-CN'
    const base = value.split('-')[0]
    if (messages[base]) return base
  }
  return 'zh-CN'
}

const i18n = createI18n({
  legacy: false,
  globalInjection: true,
  locale: resolveInitialLocale(),
  fallbackLocale: 'zh-CN',
  messages,
  missingWarn: false,
  fallbackWarn: false
})

export function currentLocale() {
  return i18n.global.locale.value
}

export function elementLocaleOf(code) {
  return (LOCALES.find((item) => item.code === code) || LOCALES[0]).element
}

export function setLocale(code) {
  if (!messages[code]) return
  i18n.global.locale.value = code
  localStorage.setItem(STORAGE_KEY, code)
  document.documentElement.setAttribute('lang', code)
}

document.documentElement.setAttribute('lang', i18n.global.locale.value)

export default i18n
