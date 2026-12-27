<template>
  <div class="admin-page">
    <div class="toolbar">
      <el-button type="primary" @click="openDialog()"><el-icon><Plus /></el-icon> {{ t('admin.categories.add') }}</el-button>
      <span class="hint">{{ t('admin.categories.hint') }}</span>
    </div>

    <div class="table-card">
      <el-table :data="tree" row-key="id" default-expand-all v-loading="loading"
        :tree-props="{ children: 'children' }">
        <el-table-column prop="name" :label="t('admin.categories.name')" min-width="220" />
        <el-table-column prop="id" label="ID" width="90" />
        <el-table-column prop="sort" :label="t('admin.categories.sort')" width="90" />
        <el-table-column :label="t('admin.categories.level')" width="120">
          <template #default="{ row }">
            <el-tag size="small" :type="row.parentId === 0 ? 'warning' : 'info'" effect="plain">
              {{ row.parentId === 0 ? t('admin.categories.levelTop') : t('admin.categories.levelChild') }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="t('common.status')" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'">
              {{ row.status === 1 ? t('admin.categories.enabled') : t('admin.categories.disabled') }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="t('common.actions')" width="160">
          <template #default="{ row }">
            <el-button size="small" text type="primary" @click="openDialog(row)">{{ t('common.edit') }}</el-button>
            <el-button size="small" text type="danger" @click="remove(row)">{{ t('common.delete') }}</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="visible" :title="form.id ? t('admin.categories.editTitle') : t('admin.categories.addTitle')" width="420px">
      <el-form :model="form" label-width="80px">
        <el-form-item :label="t('admin.categories.parent')">
          <el-select v-model="form.parentId" style="width: 100%">
            <el-option :label="t('admin.categories.asTop')" :value="0" />
            <el-option v-for="p in parents" :key="p.id" :label="p.name" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('admin.categories.name')"><el-input v-model="form.name" maxlength="50" /></el-form-item>
        <el-form-item :label="t('admin.categories.sort')"><el-input-number v-model="form.sort" :min="0" :max="999" /></el-form-item>
        <el-form-item :label="t('common.status')">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" />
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
import { computed, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '@/api'

const { t } = useI18n()
const list = ref([])
const loading = ref(false)
const visible = ref(false)
const form = reactive({ id: null, name: '', parentId: 0, sort: 0, status: 1 })

const tree = computed(() => {
  const parents = list.value.filter((c) => c.parentId === 0).sort((a, b) => a.sort - b.sort)
  return parents.map((p) => ({
    ...p,
    children: list.value.filter((c) => c.parentId === p.id).sort((a, b) => a.sort - b.sort)
  }))
})

const parents = computed(() => list.value.filter((c) => c.parentId === 0))

async function load() {
  loading.value = true
  try {
    list.value = await api.adminCategories()
  } finally {
    loading.value = false
  }
}

function openDialog(row) {
  if (row) {
    Object.assign(form, { id: row.id, name: row.name, parentId: row.parentId, sort: row.sort, status: row.status })
  } else {
    Object.assign(form, { id: null, name: '', parentId: 0, sort: 0, status: 1 })
  }
  visible.value = true
}

async function save() {
  if (!form.name.trim()) {
    ElMessage.warning(t('admin.categories.nameRequired'))
    return
  }
  await api.adminSaveCategory({ ...form })
  ElMessage.success(t('admin.categories.saved'))
  visible.value = false
  load()
}

async function remove(row) {
  await ElMessageBox.confirm(t('admin.categories.deleteConfirm', { name: row.name }), t('admin.categories.deleteTitle'), { type: 'warning' })
  await api.adminDeleteCategory(row.id)
  ElMessage.success(t('admin.categories.deleted'))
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
