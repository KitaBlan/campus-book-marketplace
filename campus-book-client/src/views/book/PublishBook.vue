<template>
  <div class="publish-book page-container">
    <el-card class="publish-card">
      <template #header>
        <h2 class="publish-title">{{ isEditing ? '编辑书籍' : '发布书籍' }}</h2>
      </template>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-width="100px"
        class="publish-form"
        v-loading="submitting"
      >
        <el-form-item label="书名" prop="title">
          <el-input v-model="form.title" placeholder="请输入书籍名称" maxlength="100" show-word-limit />
        </el-form-item>

        <el-form-item label="作者" prop="author">
          <el-input v-model="form.author" placeholder="请输入作者" maxlength="50" />
        </el-form-item>

        <el-form-item label="ISBN">
          <el-input v-model="form.isbn" placeholder="请输入ISBN编号（选填）" maxlength="20" />
        </el-form-item>

        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="原价">
              <el-input v-model.number="form.originalPrice" placeholder="原价（选填）">
                <template #suffix>元</template>
              </el-input>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="售价" prop="price">
              <el-input v-model.number="form.price" placeholder="请输入售价">
                <template #suffix>元</template>
              </el-input>
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="书籍品相" prop="conditionLevel">
          <el-radio-group v-model="form.conditionLevel">
            <el-radio :value="1">全新</el-radio>
            <el-radio :value="2">几乎全新</el-radio>
            <el-radio :value="3">良好</el-radio>
            <el-radio :value="4">一般</el-radio>
            <el-radio :value="5">较差</el-radio>
          </el-radio-group>
        </el-form-item>

        <el-form-item label="分类" prop="categoryId">
          <el-cascader
            v-model="form.categoryId"
            :options="categoryOptions"
            :props="{ value: 'id', label: 'name', checkStrictly: true, emitPath: false }"
            placeholder="请选择分类"
            clearable
            style="width: 100%"
          />
        </el-form-item>

        <el-form-item label="书籍描述">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="4"
            placeholder="请描述书籍的状况、购买理由等（选填）"
            maxlength="1000"
            show-word-limit
          />
        </el-form-item>

        <el-form-item label="上传图片">
          <ImageUploader v-model="form.images" />
        </el-form-item>

        <el-form-item>
          <el-button type="primary" @click="handleSubmit" :loading="submitting" size="large">
            发布
          </el-button>
          <el-button @click="cancel" size="large">取消</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import ImageUploader from '@/components/ImageUploader.vue'
import { createBook, getBookById, updateBook } from '@/api/book'
import { getCategories } from '@/api/admin'

const router = useRouter()
const route = useRoute()
const editId = route.query.edit ? Number(route.query.edit) : null
const isEditing = computed(() => !!editId)

const formRef = ref(null)
const submitting = ref(false)
const categories = ref([])

const categoryOptions = computed(() => {
  return buildCategoryTree(categories.value)
})

const form = reactive({
  title: '',
  author: '',
  isbn: '',
  originalPrice: null,
  price: null,
  conditionLevel: 3,
  categoryId: null,
  description: '',
  images: []
})

const rules = {
  title: [
    { required: true, message: '请输入书籍名称', trigger: 'blur' },
    { max: 100, message: '书名不能超过100个字符', trigger: 'blur' }
  ],
  author: [
    { required: true, message: '请输入作者', trigger: 'blur' }
  ],
  price: [
    { required: true, message: '请输入售价', trigger: 'blur' },
    { type: 'number', min: 0.01, message: '价格必须大于0', trigger: 'blur' }
  ],
  conditionLevel: [
    { required: true, message: '请选择书籍品相', trigger: 'change' }
  ],
  categoryId: [
    { required: true, message: '请选择分类', trigger: 'change' }
  ]
}

function buildCategoryTree(list) {
  if (!list || list.length === 0) return []
  const map = {}
  const tree = []
  list.forEach(item => {
    map[item.id] = { ...item, children: [] }
  })
  list.forEach(item => {
    if (item.parentId && map[item.parentId]) {
      map[item.parentId].children.push(map[item.id])
    } else {
      tree.push(map[item.id])
    }
  })
  return tree
}

onMounted(async () => {
  try {
    const res = await getCategories()
    categories.value = res.data || []
  } catch {
    categories.value = []
  }
  if (editId) {
    try {
      const res = await getBookById(editId)
      const book = res.data
      if (book) {
        form.title = book.title
        form.author = book.author
        form.isbn = book.isbn || ''
        form.originalPrice = book.originalPrice
        form.price = book.price
        form.conditionLevel = book.conditionLevel || 3
        form.categoryId = book.categoryId
        form.description = book.description || ''
        form.images = book.imageUrls || []
      }
    } catch {
      ElMessage.error('加载书籍信息失败')
    }
  }
})

async function handleSubmit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    if (editId) {
      const updateData = {
        title: form.title,
        author: form.author,
        isbn: form.isbn || null,
        originalPrice: form.originalPrice != null ? form.originalPrice : null,
        price: form.price,
        conditionLevel: form.conditionLevel,
        categoryId: form.categoryId,
        description: form.description || null,
        coverImage: form.images && form.images.length > 0 ? form.images[0] : null,
        imageUrls: form.images || []
      }
      await updateBook(editId, updateData)
      ElMessage.success('修改成功')
    } else {
      const submitData = {
        ...form,
        coverImage: form.images && form.images.length > 0 ? form.images[0] : ''
      }
      submitData.imageUrls = submitData.images
      delete submitData.images
      submitData.originalPrice = submitData.originalPrice != null ? submitData.originalPrice : null
      if (submitData.originalPrice == null) delete submitData.originalPrice
      if (!submitData.isbn) delete submitData.isbn
      if (!submitData.description) delete submitData.description
      await createBook(submitData)
      ElMessage.success('发布成功，请等待管理员审核')
    }
    router.push('/user/books')
  } catch {
    ElMessage.error('发布失败，请稍后重试')
  } finally {
    submitting.value = false
  }
}

function cancel() {
  router.back()
}
</script>

<style scoped lang="scss">
.publish-book {
  max-width: 760px;
  margin: 0 auto;
  padding-top: 24px;
  padding-bottom: 40px;
}

.publish-card {
  border-radius: 8px;
}

.publish-title {
  font-size: 20px;
  font-weight: 600;
  color: var(--text-primary);
  margin: 0;
}

.publish-form {
  max-width: 600px;
}
</style>
