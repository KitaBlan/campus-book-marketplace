<template>
  <div class="page publish-page">
    <h1 class="page-title serif">{{ isEdit ? t('publish.editTitle') : t('publish.createTitle') }}</h1>
    <p class="page-sub">{{ t('publish.sub') }}</p>

    <el-alert type="info" :closable="false" class="tip" show-icon>
      {{ t('publish.uploadNotice') }}
    </el-alert>

    <div class="publish-layout">
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" class="card form-card" v-loading="loading">
        <el-form-item :label="t('publish.bookTitle')" prop="title">
          <el-input v-model="form.title" size="large" :placeholder="t('publish.titlePlaceholder')" maxlength="200" show-word-limit />
        </el-form-item>

        <div class="row-2">
          <el-form-item :label="t('publish.author')" prop="author">
            <el-input v-model="form.author" :placeholder="t('publish.authorPlaceholder')" />
          </el-form-item>
          <el-form-item :label="t('publish.publisher')" prop="publisher">
            <el-input v-model="form.publisher" :placeholder="t('publish.publisherPlaceholder')" />
          </el-form-item>
        </div>

        <div class="row-3">
          <el-form-item label="ISBN" prop="isbn">
            <el-input v-model="form.isbn" :placeholder="t('publish.isbnPlaceholder')" />
          </el-form-item>
          <el-form-item :label="t('publish.major')" prop="major">
            <el-input v-model="form.major" :placeholder="t('publish.majorPlaceholder')" />
          </el-form-item>
          <el-form-item :label="t('publish.course')" prop="course">
            <el-input v-model="form.course" :placeholder="t('publish.coursePlaceholder')" />
          </el-form-item>
        </div>

        <div class="row-3">
          <el-form-item :label="t('publish.price')" prop="price">
            <el-input-number v-model="form.price" :min="0.01" :max="99999" :precision="2" :step="1" controls-position="right" />
          </el-form-item>
          <el-form-item :label="t('publish.originalPrice')" prop="originalPrice">
            <el-input-number v-model="form.originalPrice" :min="0" :max="99999" :precision="2" :step="1" controls-position="right" />
          </el-form-item>
          <el-form-item :label="t('publish.condition')" prop="conditionLevel">
            <el-select v-model="form.conditionLevel" :placeholder="t('publish.conditionPlaceholder')">
              <el-option v-for="i in 5" :key="i" :label="t('common.conditionNew', { level: i })" :value="i" />
            </el-select>
          </el-form-item>
        </div>

        <el-form-item :label="t('publish.category')" prop="categoryPath">
          <el-cascader v-model="form.categoryPath" :options="categoryOptions" :props="{ value: 'id', label: 'name', children: 'children' }"
            :placeholder="t('publish.categoryPlaceholder')" clearable style="width: 100%" />
        </el-form-item>

        <el-form-item :label="t('publish.description')" prop="description">
          <el-input v-model="form.description" type="textarea" :rows="4" maxlength="2000" show-word-limit
            :placeholder="t('publish.descPlaceholder')" />
        </el-form-item>

        <el-form-item :label="t('publish.images')">
          <el-upload v-model:file-list="fileList" list-type="picture-card" :limit="9" :http-request="uploadImage"
            :on-remove="handleRemove" accept="image/jpeg,image/png,image/webp,image/gif" :on-exceed="onExceed">
            <el-icon><Plus /></el-icon>
          </el-upload>
          <div class="upload-tip">{{ t('publish.uploadTip') }}</div>
        </el-form-item>

        <div class="form-actions">
          <el-button size="large" @click="$router.back()">{{ t('common.cancel') }}</el-button>
          <el-button type="primary" size="large" :loading="submitting" @click="submit">
            {{ isEdit ? t('publish.submitEdit') : t('publish.submit') }}
          </el-button>
        </div>
      </el-form>

      <aside class="side">
        <div class="card preview">
          <h3>{{ t('publish.previewTitle') }}</h3>
          <div class="preview-cover">
            <img v-if="coverUrl" :src="coverUrl" alt="" />
            <div v-else class="empty-cover"><el-icon :size="34"><Picture /></el-icon><span>{{ t('publish.emptyCover') }}</span></div>
          </div>
          <strong class="line-2">{{ form.title || t('publish.previewTitlePlaceholder') }}</strong>
          <span class="preview-price">¥{{ Number(form.price || 0).toFixed(2) }}</span>
        </div>
        <div class="card guide">
          <h3>{{ t('publish.guideTitle') }}</h3>
          <ul>
            <li>{{ t('publish.guide1') }}</li>
            <li>{{ t('publish.guide2') }}</li>
            <li>{{ t('publish.guide3') }}</li>
            <li>{{ t('publish.guide4') }}</li>
          </ul>
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import api from '@/api'

const route = useRoute()
const router = useRouter()
const { t } = useI18n()
const formRef = ref()
const categories = ref([])
const fileList = ref([])
const loading = ref(false)
const submitting = ref(false)
const isEdit = computed(() => !!route.params.id)

const form = reactive({
  title: '',
  author: '',
  publisher: '',
  isbn: '',
  major: '',
  course: '',
  price: null,
  originalPrice: null,
  conditionLevel: 4,
  categoryPath: [],
  description: ''
})

const rules = computed(() => ({
  title: [{ required: true, message: t('publish.titleRequired'), trigger: 'blur' }],
  price: [{ required: true, message: t('publish.priceRequired'), trigger: 'blur' }],
  conditionLevel: [{ required: true, message: t('publish.conditionRequired'), trigger: 'change' }],
  categoryPath: [{ required: true, type: 'array', message: t('publish.categoryRequired'), trigger: 'change' }],
  isbn: [{ pattern: /^$|^[0-9Xx-]{10,17}$/, message: t('publish.isbnInvalid'), trigger: 'blur' }]
}))

const categoryOptions = computed(() => categories.value)
const coverUrl = computed(() => fileList.value[0]?.url || '')

async function uploadImage(options) {
  const file = options.file
  if (file.size > 10 * 1024 * 1024) {
    ElMessage.error(t('publish.imageTooLarge'))
    options.onError(new Error('size'))
    return
  }
  if (!['image/jpeg', 'image/png', 'image/webp', 'image/gif'].includes(file.type)) {
    ElMessage.error(t('publish.imageTypeInvalid'))
    options.onError(new Error('type'))
    return
  }
  try {
    const data = await api.uploadImage(file, 'book')
    options.onSuccess(data)
    const target = fileList.value.find((f) => f.uid === file.uid)
    if (target) {
      target.url = data.url
      target.status = 'success'
    }
  } catch (e) {
    options.onError(e)
  }
}

function handleRemove(file) {
  fileList.value = fileList.value.filter((f) => f.uid !== file.uid)
}

function onExceed() {
  ElMessage.warning(t('publish.maxImages'))
}

async function loadCategories() {
  categories.value = await api.categories()
}

async function loadBook() {
  loading.value = true
  try {
    const book = await api.bookDetail(route.params.id)
    if (!book.owner) {
      ElMessage.error(t('publish.notOwner'))
      router.replace('/my-books')
      return
    }
    Object.assign(form, {
      title: book.title,
      author: book.author,
      publisher: book.publisher,
      isbn: book.isbn,
      major: book.major,
      course: book.course,
      price: Number(book.price),
      originalPrice: book.originalPrice ? Number(book.originalPrice) : null,
      conditionLevel: book.conditionLevel,
      categoryPath: categoryPathOf(book.categoryId),
      description: book.description
    })
    fileList.value = (book.images || []).map((url, i) => ({ name: `image-${i}`, url, uid: -(i + 1), status: 'success' }))
  } finally {
    loading.value = false
  }
}

function categoryPathOf(categoryId) {
  for (const parent of categories.value) {
    if (parent.id === categoryId) return [parent.id]
    if (parent.children?.some((c) => c.id === categoryId)) {
      return [parent.id, categoryId]
    }
  }
  return []
}

async function submit() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    if (!fileList.value.length) {
      ElMessage.warning(t('publish.needImage'))
      return
    }
    submitting.value = true
    try {
      const payload = {
        title: form.title,
        author: form.author,
        publisher: form.publisher,
        isbn: form.isbn,
        major: form.major,
        course: form.course,
        price: form.price,
        originalPrice: form.originalPrice,
        conditionLevel: form.conditionLevel,
        categoryId: form.categoryPath[form.categoryPath.length - 1],
        description: form.description,
        images: fileList.value.map((f) => f.url).filter(Boolean)
      }
      if (isEdit.value) {
        await api.updateBook(route.params.id, payload)
        ElMessage.success(t('publish.savedEdit'))
      } else {
        await api.publishBook(payload)
        ElMessage.success(t('publish.published'))
      }
      router.push('/my-books')
    } finally {
      submitting.value = false
    }
  })
}

onMounted(async () => {
  await loadCategories()
  if (isEdit.value) await loadBook()
})
</script>

<style scoped>
.tip {
  margin-bottom: 18px;
  border-radius: 12px;
}

.publish-layout {
  display: flex;
  gap: 22px;
  align-items: flex-start;
}

.form-card {
  flex: 1;
  padding: 26px 28px;
  min-width: 0;
}

.row-2 {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
}

.row-3 {
  display: grid;
  grid-template-columns: 1fr 1fr 1fr;
  gap: 16px;
}

.row-2 :deep(.el-input-number),
.row-3 :deep(.el-input-number) {
  width: 100%;
}

.row-3 :deep(.el-select) {
  width: 100%;
}

.upload-tip {
  font-size: 12px;
  color: var(--muted);
  margin-top: 4px;
}

.form-actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 10px;
}

.side {
  width: 280px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.preview,
.guide {
  padding: 20px;
}

.preview h3,
.guide h3 {
  font-size: 14px;
  margin-bottom: 12px;
}

.preview-cover {
  aspect-ratio: 3 / 4;
  background: #f2efe7;
  border-radius: 12px;
  overflow: hidden;
  display: grid;
  place-items: center;
  margin-bottom: 12px;
}

.preview-cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.empty-cover {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  color: #b3aa98;
  font-size: 12px;
}

.preview strong {
  font-size: 14px;
  display: block;
  line-height: 1.5;
}

.preview-price {
  display: block;
  margin-top: 6px;
  color: var(--danger);
  font-weight: 800;
  font-size: 18px;
}

.guide ul {
  margin: 0;
  padding-left: 18px;
  color: var(--muted);
  font-size: 12px;
  line-height: 2;
}

@media (max-width: 900px) {
  .publish-layout {
    flex-direction: column;
  }
  .side {
    width: 100%;
  }
  .row-2,
  .row-3 {
    grid-template-columns: 1fr;
  }
}
</style>
