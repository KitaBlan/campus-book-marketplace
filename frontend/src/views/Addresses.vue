<template>
  <div class="page address-page">
    <h1 class="page-title serif">{{ t('addresses.title') }}</h1>
    <p class="page-sub">{{ t('addresses.sub') }}</p>

    <el-card shadow="never" class="address-card">
      <template #header>
        <div class="card-head">
          <div>
            <strong>{{ t('addresses.myAddresses') }}</strong>
            <span class="muted">{{ t('addresses.count', { count: list.length }) }}</span>
          </div>
          <el-button type="primary" :disabled="list.length >= 20" @click="openDialog()">{{ t('addresses.add') }}</el-button>
        </div>
      </template>

      <el-table v-loading="loading" :data="list" stripe>
        <el-table-column :label="t('addresses.receiver')" width="140">
          <template #default="{ row }">
            <div class="receiver">
              <strong>{{ row.receiver }}</strong>
              <el-tag v-if="row.isDefault === 1" size="small" type="success" effect="plain">{{ t('addresses.defaultTag') }}</el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="phone" :label="t('addresses.phone')" width="140" />
        <el-table-column :label="t('addresses.regionDetail')" min-width="260">
          <template #default="{ row }">
            <div class="addr-text">{{ row.region }} {{ row.detail }}</div>
          </template>
        </el-table-column>
        <el-table-column :label="t('common.actions')" width="220" align="right">
          <template #default="{ row }">
            <el-button v-if="row.isDefault !== 1" text size="small" @click="setDefault(row)">{{ t('addresses.setDefault') }}</el-button>
            <el-button text size="small" @click="openDialog(row)">{{ t('common.edit') }}</el-button>
            <el-button text size="small" type="danger" @click="remove(row)">{{ t('common.delete') }}</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!loading && !list.length" :description="t('addresses.empty')">
        <el-button type="primary" @click="openDialog()">{{ t('addresses.add') }}</el-button>
      </el-empty>
    </el-card>

    <el-dialog v-model="dialogVisible" :title="form.id ? t('addresses.editTitle') : t('addresses.addTitle')" width="480px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item :label="t('addresses.receiver')" prop="receiver">
          <el-input v-model="form.receiver" maxlength="50" :placeholder="t('addresses.receiverPlaceholder')" />
        </el-form-item>
        <el-form-item :label="t('addresses.phone')" prop="phone">
          <el-input v-model="form.phone" maxlength="11" :placeholder="t('addresses.phonePlaceholder')" />
        </el-form-item>
        <el-form-item :label="t('addresses.region')" prop="region">
          <el-input v-model="form.region" maxlength="100" :placeholder="t('addresses.regionPlaceholder')" />
        </el-form-item>
        <el-form-item :label="t('addresses.detail')" prop="detail">
          <el-input v-model="form.detail" type="textarea" :rows="2" maxlength="120" show-word-limit
            :placeholder="t('addresses.detailPlaceholder')" />
        </el-form-item>
        <el-form-item :label="t('addresses.setDefault')">
          <el-switch v-model="form.isDefault" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">{{ t('common.cancel') }}</el-button>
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
const saving = ref(false)
const dialogVisible = ref(false)
const formRef = ref()

const form = reactive({ id: null, receiver: '', phone: '', region: '', detail: '', isDefault: false })

const rules = computed(() => ({
  receiver: [{ required: true, message: t('addresses.receiverRequired'), trigger: 'blur' }],
  phone: [
    { required: true, message: t('profile.phoneRequired'), trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: t('auth.phoneInvalid'), trigger: 'blur' }
  ],
  region: [{ required: true, message: t('addresses.regionRequired'), trigger: 'blur' }],
  detail: [{ required: true, message: t('addresses.detailRequired'), trigger: 'blur' }]
}))

async function load() {
  loading.value = true
  try {
    list.value = await api.addresses()
  } finally {
    loading.value = false
  }
}

function openDialog(row) {
  if (!row && list.value.length >= 20) {
    ElMessage.warning(t('addresses.limitReached'))
    return
  }
  if (row) {
    Object.assign(form, {
      id: row.id,
      receiver: row.receiver,
      phone: row.phone,
      region: row.region,
      detail: row.detail,
      isDefault: row.isDefault === 1
    })
  } else {
    Object.assign(form, {
      id: null,
      receiver: '',
      phone: '',
      region: '',
      detail: '',
      isDefault: list.value.length === 0
    })
  }
  dialogVisible.value = true
}

async function save() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    const payload = {
      receiver: form.receiver,
      phone: form.phone,
      region: form.region,
      detail: form.detail,
      isDefault: form.isDefault
    }
    if (form.id) {
      await api.updateAddress(form.id, payload)
    } else {
      await api.saveAddress(payload)
    }
    ElMessage.success(t('addresses.saved'))
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function setDefault(row) {
  await api.setDefaultAddress(row.id)
  ElMessage.success(t('addresses.defaultSet'))
  load()
}

async function remove(row) {
  await ElMessageBox.confirm(t('addresses.deleteConfirm'), t('profile.addressDeleteTitle'), {
    type: 'warning',
    confirmButtonText: t('common.delete'),
    cancelButtonText: t('common.cancel')
  })
  await api.deleteAddress(row.id)
  ElMessage.success(t('addresses.deleted'))
  load()
}

onMounted(load)
</script>

<style scoped>
.address-card {
  border-radius: var(--radius);
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.card-head strong {
  font-size: 15px;
  margin-right: 10px;
}

.card-head .muted {
  font-size: 12px;
}

.receiver {
  display: flex;
  align-items: center;
  gap: 8px;
}

.addr-text {
  color: #4a5a63;
  font-size: 13px;
}
</style>
