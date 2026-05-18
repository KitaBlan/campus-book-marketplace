<template>
  <div class="admin-announcements page-container">
    <div class="page-header">
      <h2 class="page-title">公告管理</h2>
      <el-button type="primary" @click="openCreateDialog" :icon="Plus">发布公告</el-button>
    </div>

    <el-table :data="announcements" v-loading="loading" stripe border>
      <el-table-column label="封面" width="80">
        <template #default="{ row }">
          <el-image v-if="row.coverImage" :src="row.coverImage" fit="cover" style="width:50px;height:50px;border-radius:4px" />
          <span v-else class="no-cover">-</span>
        </template>
      </el-table-column>
      <el-table-column prop="title" label="标题" min-width="180" show-overflow-tooltip />
      <el-table-column label="类型" width="100" align="center">
        <template #default="{ row }">
          <el-tag :type="typeTag(row.type)" size="small">{{ typeLabel(row.type) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="sortOrder" label="排序" width="70" align="center" />
      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }">
          <el-switch :model-value="row.status === 1" :loading="row._loading"
            @change="(val) => toggleStatus(row, val)" active-text="发布" inactive-text="草稿" />
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="170">
        <template #default="{ row }">{{ formatDate(row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="160" align="center">
        <template #default="{ row }">
          <el-button size="small" text type="primary" @click="openEditDialog(row)">编辑</el-button>
          <el-button size="small" text type="danger" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination-wrapper" v-if="total > 0">
      <el-pagination v-model:current-page="page" :page-size="pageSize" :total="total"
        layout="total, prev, pager, next" @current-change="fetchAnnouncements" />
    </div>

    <el-dialog v-model="dialog.visible" :title="dialog.isEdit ? '编辑公告' : '发布公告'" width="620px">
      <el-form ref="formRef" :model="dialog.form" :rules="dialogRules" label-width="80px">
        <el-form-item label="类型" prop="type">
          <el-radio-group v-model="dialog.form.type">
            <el-radio value="banner">轮播图</el-radio>
            <el-radio value="text">文字公告</el-radio>
            <el-radio value="popup">弹窗公告</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="标题" prop="title">
          <el-input v-model="dialog.form.title" placeholder="请输入公告标题" maxlength="100" show-word-limit />
        </el-form-item>
        <el-form-item label="内容" prop="content" v-if="dialog.form.type !== 'banner'">
          <el-input v-model="dialog.form.content" type="textarea" :rows="5" placeholder="请输入公告内容" maxlength="2000" show-word-limit />
        </el-form-item>
        <el-form-item label="封面图" v-if="dialog.form.type === 'banner'">
          <el-input v-model="dialog.form.coverImage" placeholder="请输入封面图URL" />
        </el-form-item>
        <el-form-item label="跳转链接">
          <el-input v-model="dialog.form.linkUrl" placeholder="点击公告跳转的链接（可选）" />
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
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { getAnnouncements, createAnnouncement, updateAnnouncement, deleteAnnouncement } from '@/api/admin'

const loading = ref(false)
const formRef = ref(null)
const total = ref(0)
const page = ref(1)
const pageSize = ref(15)
const announcements = ref([])

const dialog = reactive({
  visible: false, isEdit: false, submitting: false,
  form: { id: null, title: '', content: '', type: 'text', coverImage: '', linkUrl: '', sortOrder: 0 }
})

const dialogRules = {
  title: [{ required: true, message: '请输入公告标题', trigger: 'blur' }],
  type: [{ required: true, message: '请选择类型', trigger: 'change' }]
}

onMounted(() => fetchAnnouncements())

function typeTag(t) { return { banner: 'danger', text: 'primary', popup: 'warning' }[t] || 'info' }
function typeLabel(t) { return { banner: '轮播图', text: '文字公告', popup: '弹窗公告' }[t] || t }

async function fetchAnnouncements() {
  loading.value = true
  try {
    const res = await getAnnouncements()
    const data = res.data
    announcements.value = Array.isArray(data) ? data : (data.records || [])
    total.value = data.total || (Array.isArray(data) ? data.length : 0)
  } catch { announcements.value = [] } finally { loading.value = false }
}

function openCreateDialog() {
  dialog.isEdit = false
  dialog.form = { id: null, title: '', content: '', type: 'text', coverImage: '', linkUrl: '', sortOrder: 0 }
  dialog.visible = true
}

function openEditDialog(row) {
  dialog.isEdit = true
  dialog.form = {
    id: row.id, title: row.title, content: row.content || '', type: row.type || 'text',
    coverImage: row.coverImage || '', linkUrl: row.linkUrl || '', sortOrder: row.sortOrder || 0
  }
  dialog.visible = true
}

async function handleSave() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  dialog.submitting = true
  try {
    const data = {
      title: dialog.form.title, content: dialog.form.content, type: dialog.form.type,
      coverImage: dialog.form.coverImage, linkUrl: dialog.form.linkUrl, sortOrder: dialog.form.sortOrder
    }
    if (dialog.isEdit) {
      await updateAnnouncement(dialog.form.id, data)
      ElMessage.success('更新成功')
    } else {
      await createAnnouncement(data)
      ElMessage.success('发布成功')
    }
    dialog.visible = false
    fetchAnnouncements()
  } catch { ElMessage.error('操作失败') } finally { dialog.submitting = false }
}

async function toggleStatus(row, published) {
  row._loading = true
  try {
    await updateAnnouncement(row.id, { status: published ? 1 : 0 })
    row.status = published ? 1 : 0
    ElMessage.success(published ? '已发布' : '已设为草稿')
  } catch { ElMessage.error('操作失败') } finally { row._loading = false }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定要删除公告"${row.title}"吗？`, '提示', { type: 'warning' })
    await deleteAnnouncement(row.id)
    ElMessage.success('删除成功')
    fetchAnnouncements()
  } catch { /* cancelled */ }
}

function formatDate(d) { return d ? new Date(d).toLocaleString('zh-CN') : '' }
</script>

<style scoped lang="scss">
.admin-announcements { max-width: 1100px; margin: 0 auto; padding-top: 16px; }
.page-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; }
.page-title { font-size: 22px; font-weight: 600; margin: 0; }
.no-cover { color: #ccc; font-size: 20px; }
.pagination-wrapper { display: flex; justify-content: center; margin-top: 20px; }
</style>
