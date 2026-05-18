<template>
  <div class="image-uploader">
    <el-upload
      action="/api/file/upload"
      list-type="picture-card"
      :headers="{ Authorization: 'Bearer ' + token }"
      :on-success="onSuccess"
      :on-error="onError"
      :on-remove="onRemove"
      :before-upload="beforeUpload"
      :file-list="showFiles"
      :limit="maxCount"
      multiple
    >
      <el-icon><Plus /></el-icon>
    </el-upload>
  </div>
</template>

<script setup>
import { ref, watch } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'

const props = defineProps({
  modelValue: { type: Array, default: () => [] },
  maxCount: { type: Number, default: 9 }
})
const emit = defineEmits(['update:modelValue'])

const token = ref(localStorage.getItem('token') || '')
const uploadedUrls = ref([...props.modelValue])
const showFiles = ref([])

// Sync external → internal
watch(() => props.modelValue, (urls) => {
  const arr = urls || []
  uploadedUrls.value = [...arr]
  showFiles.value = arr.map((url, i) => ({ uid: -1 - i, url, name: 'img' + i, status: 'success' }))
}, { immediate: true })

function syncUp() {
  emit('update:modelValue', [...uploadedUrls.value])
}

function beforeUpload(file) {
  if (!file.type.startsWith('image/')) { ElMessage.error('只能上传图片'); return false }
  if (file.size / 1024 / 1024 > 10) { ElMessage.error('图片不能超过10MB'); return false }
  return true
}

function onSuccess(response, uploadFile) {
  if (response.code === 200 && response.data?.url) {
    const url = response.data.url
    uploadedUrls.value.push(url)
    // Also set url on file object for Element Plus thumbnail
    uploadFile.url = url
    syncUp()
  }
}

function onError() {
  ElMessage.error('上传失败')
}

function onRemove(uploadFile) {
  const url = uploadFile.url
  if (url) {
    uploadedUrls.value = uploadedUrls.value.filter(u => u !== url)
  }
  syncUp()
}
</script>

<style scoped>
.image-uploader { width: 100%; }
</style>
