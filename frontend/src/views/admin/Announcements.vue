<template>
  <div class="admin-page">
    <div class="toolbar">
      <el-button type="primary" @click="openDialog()"><el-icon><Plus /></el-icon> {{ t('admin.announcements.publish') }}</el-button>
      <span class="hint">{{ t('admin.announcements.hint') }}</span>
    </div>

    <div class="table-card">
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column prop="title" :label="t('admin.announcements.title')" min-width="220" />
        <el-table-column :label="t('admin.announcements.type')" width="110">
          <template #default="{ row }">
            <el-tag size="small" :type="typeTag(row.type)" effect="plain">{{ typeLabel(row.type) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="t('common.status')" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'">
              {{ row.status === 1 ? t('admin.announcements.online') : t('admin.announcements.offline') }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="publishTime" :label="t('admin.announcements.publishTime')" width="170">
          <template #default="{ row }">{{ formatTime(row.publishTime) }}</template>
        </el-table-column>
        <el-table-column :label="t('common.actions')" width="150">
          <template #default="{ row }">
            <el-button size="small" text type="primary" @click="openDialog(row)">{{ t('common.edit') }}</el-button>
            <el-button size="small" text type="danger" @click="remove(row)">{{ t('common.delete') }}</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="visible" :title="form.id ? t('admin.announcements.editTitle') : t('admin.announcements.publish')" width="520px">
      <el-form :model="form" label-width="70px">
        <el-form-item :label="t('admin.announcements.title')"><el-input v-model="form.title" maxlength="200" /></el-form-item>
        <el-form-item :label="t('admin.announcements.type')">
          <el-select v-model="form.type" style="width: 100%">
            <el-option :label="t('admin.announcements.typePopup')" value="popup" />
            <el-option :label="t('admin.announcements.typeScroll')" value="scroll" />
            <el-option :label="t('admin.announcements.typeNormal')" value="normal" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('admin.announcements.content')">
          <el-input v-model="form.content" type="textarea" :rows="5" maxlength="2000" show-word-limit />
        </el-form-item>
        <el-form-item :label="t('common.status')">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" :active-text="t('admin.announcements.show')" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="visible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" @click="save">{{ t('common.save') }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '@/api'

const { t } = useI18n()
const list = ref([])
const loading = ref(false)
const visible = ref(false)
const form = reactive({ id: null, title: '', content: '', type: 'normal', status: 1 })

function typeLabel(type) {
  const map = {
    popup: t('admin.announcements.labelPopup'),
    scroll: t('admin.announcements.labelScroll'),
    normal: t('admin.announcements.labelNormal')
  }
  return map[type] || type
}

function typeTag(type) {
  return { popup: 'danger', scroll: 'warning', normal: 'info' }[type] || 'info'
}

function formatTime(v) {
  return v ? String(v).replace('T', ' ').slice(0, 16) : ''
}

async function load() {
  loading.value = true
  try {
    list.value = await api.adminAnnouncements()
  } finally {
    loading.value = false
  }
}

function openDialog(row) {
  if (row) {
    Object.assign(form, { id: row.id, title: row.title, content: row.content, type: row.type, status: row.status })
  } else {
    Object.assign(form, { id: null, title: '', content: '', type: 'normal', status: 1 })
  }
  visible.value = true
}

async function save() {
  if (!form.title.trim() || !form.content.trim()) {
    ElMessage.warning(t('admin.announcements.titleContentRequired'))
    return
  }
  const payload = { title: form.title, content: form.content, type: form.type, status: form.status }
  if (form.id) {
    await api.adminUpdateAnnouncement(form.id, payload)
  } else {
    await api.adminCreateAnnouncement(payload)
  }
  ElMessage.success(t('admin.announcements.saved'))
  visible.value = false
  load()
}

async function remove(row) {
  await ElMessageBox.confirm(t('admin.announcements.deleteConfirm', { title: row.title }), t('admin.announcements.deleteTitle'), { type: 'warning' })
  await api.adminDeleteAnnouncement(row.id)
  ElMessage.success(t('admin.announcements.deleted'))
  load()
}

onMounted(load)
</script>

<style scoped>
.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}

.hint {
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
