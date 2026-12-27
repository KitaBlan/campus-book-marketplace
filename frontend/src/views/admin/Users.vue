<template>
  <div class="admin-page">
    <div class="toolbar">
      <el-input v-model="keyword" :placeholder="t('admin.users.searchPlaceholder')" clearable style="width: 280px"
        @keyup.enter="load(1)" @clear="load(1)">
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>
      <el-button type="primary" @click="load(1)">{{ t('common.search') }}</el-button>
    </div>

    <div class="table-card">
      <el-table :data="users" v-loading="loading" stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="username" :label="t('admin.users.username')" min-width="120" />
        <el-table-column prop="nickname" :label="t('admin.users.nickname')" min-width="120" />
        <el-table-column prop="phone" :label="t('admin.users.phone')" min-width="130" />
        <el-table-column prop="email" :label="t('admin.users.email')" min-width="190" show-overflow-tooltip />
        <el-table-column prop="creditScore" :label="t('admin.users.creditScore')" width="90" align="center" />
        <el-table-column :label="t('admin.users.role')" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.role === 'ADMIN' ? 'warning' : 'info'" size="small" effect="plain">
              {{ row.role === 'ADMIN' ? t('admin.users.roleAdmin') : t('admin.users.roleStudent') }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="t('common.status')" width="100" align="center">
          <template #default="{ row }">
            <el-switch :model-value="row.status === 1" :disabled="row.role === 'ADMIN'"
              @change="(v) => toggle(row, v)" />
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" :label="t('admin.users.registeredAt')" width="170">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination background layout="total, prev, pager, next" :total="total" :page-size="size"
          :current-page="page" @current-change="load" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '@/api'

const { t } = useI18n()
const users = ref([])
const total = ref(0)
const page = ref(1)
const size = 10
const keyword = ref('')
const loading = ref(false)

function formatTime(v) {
  return v ? String(v).replace('T', ' ').slice(0, 16) : ''
}

async function load(p = 1) {
  page.value = p
  loading.value = true
  try {
    const data = await api.adminUsers({ page: p, size, keyword: keyword.value || undefined })
    users.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

async function toggle(row, enable) {
  const name = row.nickname || row.username
  try {
    await ElMessageBox.confirm(
      enable ? t('admin.users.enableConfirm', { name }) : t('admin.users.disableConfirm', { name }),
      enable ? t('admin.users.enableTitle') : t('admin.users.disableTitle'),
      { type: 'warning' }
    )
  } catch (e) {
    return
  }
  await api.adminUserStatus(row.id, enable ? 1 : 0)
  ElMessage.success(enable ? t('admin.users.enabled') : t('admin.users.disabled'))
  load(page.value)
}

onMounted(() => load(1))
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 10px;
  margin-bottom: 16px;
}

.table-card {
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 14px;
  padding: 18px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
