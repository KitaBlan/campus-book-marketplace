<template>
  <div class="admin-categories page-container">
    <div class="page-header">
      <h2 class="page-title">分类管理</h2>
      <el-button type="primary" @click="openCreateDialog" :icon="Plus">添加分类</el-button>
    </div>

    <el-table
      :data="categories"
      v-loading="loading"
      stripe
      style="width: 100%"
      border
      row-key="id"
      default-expand-all
    >
      <el-table-column prop="name" label="分类名称" min-width="200" />
      <el-table-column label="父分类" width="150">
        <template #default="{ row }">
          {{ getParentName(row.parentId) }}
        </template>
      </el-table-column>
      <el-table-column prop="sortOrder" label="排序" width="80" align="center" />
      <el-table-column label="操作" width="200" align="center">
        <template #default="{ row }">
          <el-button size="small" text type="primary" @click="openEditDialog(row)">编辑</el-button>
          <el-button size="small" text type="danger" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- Create/Edit Dialog -->
    <el-dialog
      v-model="dialog.visible"
      :title="dialog.isEdit ? '编辑分类' : '添加分类'"
      width="450px"
    >
      <el-form
        ref="formRef"
        :model="dialog.form"
        :rules="dialogRules"
        label-width="80px"
      >
        <el-form-item label="分类名称" prop="name">
          <el-input v-model="dialog.form.name" placeholder="请输入分类名称" />
        </el-form-item>
        <el-form-item label="父分类">
          <el-select
            v-model="dialog.form.parentId"
            placeholder="无（顶级分类）"
            clearable
            style="width: 100%"
          >
            <el-option label="无（顶级分类）" :value="null" />
            <el-option
              v-for="cat in rootCategories"
              :key="cat.id"
              :label="cat.name"
              :value="cat.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="dialog.form.sortOrder" :min="0" :max="999" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="dialog.submitting" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, reactive } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { getCategories, createCategory, updateCategory, deleteCategory } from '@/api/admin'

const loading = ref(false)
const formRef = ref(null)
const categories = ref([])

const dialog = reactive({
  visible: false,
  isEdit: false,
  submitting: false,
  form: {
    id: null,
    name: '',
    parentId: null,
    sortOrder: 0
  }
})

const dialogRules = {
  name: [
    { required: true, message: '请输入分类名称', trigger: 'blur' },
    { max: 20, message: '名称不能超过20个字符', trigger: 'blur' }
  ]
}

const rootCategories = computed(() => categories.value.filter(c => !c.parentId))

onMounted(() => {
  fetchCategories()
})

async function fetchCategories() {
  loading.value = true
  try {
    const res = await getCategories()
    categories.value = res.data || []
  } catch {
    categories.value = []
  } finally {
    loading.value = false
  }
}

function getParentName(parentId) {
  if (!parentId) return '-'
  const parent = categories.value.find(c => c.id === parentId)
  return parent?.name || '未知'
}

function openCreateDialog() {
  dialog.isEdit = false
  dialog.form = { id: null, name: '', parentId: null, sortOrder: 0 }
  dialog.visible = true
}

function openEditDialog(row) {
  dialog.isEdit = true
  dialog.form = {
    id: row.id,
    name: row.name,
    parentId: row.parentId,
    sortOrder: row.sortOrder || 0
  }
  dialog.visible = true
}

async function handleSave() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  dialog.submitting = true
  try {
    if (dialog.isEdit) {
      await updateCategory(dialog.form.id, {
        name: dialog.form.name,
        parentId: dialog.form.parentId,
        sortOrder: dialog.form.sortOrder
      })
      ElMessage.success('更新成功')
    } else {
      await createCategory({
        name: dialog.form.name,
        parentId: dialog.form.parentId,
        sortOrder: dialog.form.sortOrder
      })
      ElMessage.success('创建成功')
    }
    dialog.visible = false
    fetchCategories()
  } catch {
    ElMessage.error('操作失败')
  } finally {
    dialog.submitting = false
  }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定要删除分类"${row.name}"吗？`, '提示', {
      type: 'warning'
    })
    await deleteCategory(row.id)
    ElMessage.success('删除成功')
    fetchCategories()
  } catch {
    // cancelled
  }
}
</script>

<style scoped lang="scss">
.admin-categories {
  max-width: 860px;
  margin: 0 auto;
  padding-top: 16px;
}

.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}

.page-title {
  font-size: 22px;
  font-weight: 600;
  margin: 0;
}
</style>
