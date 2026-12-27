// 检查前端语言包覆盖：扫描源码中的 t('...') 调用，逐个语言包对比缺失键。
// 用法：node scripts/check-i18n.mjs
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath, pathToFileURL } from 'node:url'

const here = path.dirname(fileURLToPath(import.meta.url))
const root = path.join(here, '..', 'frontend', 'src')
const localeDir = path.join(root, 'locales')
const locales = ['zh-CN', 'en', 'ja', 'ko', 'es', 'fr']

function walk(dir, files = []) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name)
    if (entry.isDirectory()) {
      if (entry.name !== 'locales') walk(full, files)
    } else if (/\.(vue|js)$/.test(entry.name)) {
      files.push(full)
    }
  }
  return files
}

const used = new Set()
for (const file of walk(root)) {
  const text = fs.readFileSync(file, 'utf8')
  for (const m of text.matchAll(/(?:\$|\b)t\(\s*['"]([\w.]+)['"]/g)) used.add(m[1])
}

function flatten(obj, prefix = '', out = new Set()) {
  for (const [k, v] of Object.entries(obj)) {
    const key = prefix ? `${prefix}.${k}` : k
    if (v && typeof v === 'object') flatten(v, key, out)
    else out.add(key)
  }
  return out
}

const maps = {}
for (const locale of locales) {
  const mod = await import(pathToFileURL(path.join(localeDir, `${locale}.js`)).href)
  maps[locale] = flatten(mod.default)
}

let failed = false
for (const locale of locales) {
  const missing = [...used].filter((key) => !maps[locale].has(key))
  console.log(`${locale}: keys=${maps[locale].size} used=${used.size} missing=${missing.length}`)
  if (missing.length) {
    failed = true
    console.log('  missing:', missing.slice(0, 20).join(', '))
  }
}
process.exit(failed ? 1 : 0)
