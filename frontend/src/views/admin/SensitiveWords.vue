<template>
  <div class="admin-page">
    <div class="toolbar">
      <el-input v-model="keyword" :placeholder="t('admin.sensitiveWords.searchPlaceholder')" clearable style="width: 220px" />
      <el-button type="primary" @click="openAdd">{{ t('admin.sensitiveWords.add') }}</el-button>
      <div class="spacer"></div>
      <span class="tip">{{ t('admin.sensitiveWords.tip') }}</span>
    </div>

    <div class="table-card">
      <el-table :data="filtered" v-loading="loading" stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="word" :label="t('admin.sensitiveWords.word')" min-width="160" />
        <el-table-column :label="t('admin.sensitiveWords.level')" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="levelType(row.level)" size="small">L{{ row.level }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="t('admin.sensitiveWords.category')" width="140">
          <template #default="{ row }">{{ categoryText(row.category) }}</template>
        </el-table-column>
        <el-table-column :label="t('common.status')" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.enabled === 1 ? 'success' : 'info'" size="small" effect="plain">
              {{ row.enabled === 1 ? t('admin.categories.enabled') : t('admin.categories.disabled') }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="t('admin.sensitiveWords.createdAt')" width="160">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column :label="t('common.actions')" width="90" fixed="right">
          <template #default="{ row }">
            <el-button text type="danger" size="small" @click="remove(row)">{{ t('common.delete') }}</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && !filtered.length" :description="t('admin.sensitiveWords.empty')" :image-size="70" />
    </div>

    <el-dialog v-model="addVisible" :title="t('admin.sensitiveWords.add')" width="420px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item :label="t('admin.sensitiveWords.word')" prop="word">
          <el-input v-model="form.word" maxlength="50" :placeholder="t('admin.sensitiveWords.wordPlaceholder')" />
        </el-form-item>
        <el-form-item :label="t('admin.sensitiveWords.level')" prop="level">
          <el-radio-group v-model="form.level">
            <el-radio :value="1">{{ t('admin.sensitiveWords.levelLow') }}</el-radio>
            <el-radio :value="2">{{ t('admin.sensitiveWords.levelMid') }}</el-radio>
            <el-radio :value="3">{{ t('admin.sensitiveWords.levelHigh') }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item :label="t('admin.sensitiveWords.category')" prop="category">
          <el-select v-model="form.category" filterable allow-create default-first-option
            :placeholder="t('admin.sensitiveWords.categoryPlaceholder')" style="width: 100%">
            <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addVisible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="saving" @click="save">{{ t('common.save') }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '@/api'

const { t } = useI18n()
const list = ref([])
const loading = ref(false)
const keyword = ref('')
const addVisible = ref(false)
const saving = ref(false)
const formRef = ref()

const categories = ['general', 'academic', 'fraud', 'abuse', 'illegal', 'porn']

const form = reactive({ word: '', level: 1, category: 'general' })

const rules = computed(() => ({
  word: [{ required: true, message: t('admin.sensitiveWords.wordRequired'), trigger: 'blur' }],
  level: [{ required: true, message: t('admin.sensitiveWords.levelRequired'), trigger: 'change' }],
  category: [{ required: true, message: t('admin.sensitiveWords.categoryRequired'), trigger: 'change' }]
}))

const filtered = computed(() => {
  const kw = keyword.value.trim()
  if (!kw) return list.value
  return list.value.filter((w) => w.word.includes(kw))
})

function levelType(level) {
  return { 1: 'info', 2: 'warning', 3: 'danger' }[level] || 'info'
}

function categoryText(c) {
  const map = {
    general: t('admin.sensitiveWords.cat.general'),
    academic: t('admin.sensitiveWords.cat.academic'),
    fraud: t('admin.sensitiveWords.cat.fraud'),
    abuse: t('admin.sensitiveWords.cat.abuse'),
    illegal: t('admin.sensitiveWords.cat.illegal'),
    porn: t('admin.sensitiveWords.cat.porn')
  }
  return map[c] || c
}

function formatTime(v) {
  return v ? String(v).replace('T', ' ').slice(0, 16) : ''
}

async function load() {
  loading.value = true
  try {
    list.value = await api.adminSensitiveWords()
  } finally {
    loading.value = false
  }
}

function openAdd() {
  Object.assign(form, { word: '', level: 1, category: 'general' })
  addVisible.value = true
}

async function save() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    await api.adminAddSensitiveWord({ ...form })
    ElMessage.success(t('admin.sensitiveWords.added'))
    addVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function remove(row) {
  await ElMessageBox.confirm(t('admin.sensitiveWords.deleteConfirm', { word: row.word }), t('admin.sensitiveWords.deleteTitle'), { type: 'warning' })
  await api.adminDeleteSensitiveWord(row.id)
  ElMessage.success(t('admin.sensitiveWords.deleted'))
  load()
}

onMounted(load)
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 10px;
  align-items: center;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.spacer {
  flex: 1;
}

.tip {
  font-size: 12px;
  color: var(--muted);
}

.table-card {
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 14px;
  padding: 18px;
}
</style>
