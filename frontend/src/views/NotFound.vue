<template>
  <div class="not-found">
    <div class="code serif">404</div>
    <h2>{{ t('notFound.title') }}</h2>
    <p>{{ t('notFound.desc') }}</p>
    <el-button type="primary" size="large" @click="$router.push('/')">{{ t('notFound.backHome') }}</el-button>
  </div>
</template>

<script setup>
import { useI18n } from 'vue-i18n'

const { t } = useI18n()
</script>

<style scoped>
.not-found {
  min-height: 60vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 14px;
  text-align: center;
  padding: 60px 20px;
}

.code {
  font-size: 96px;
  color: var(--brand);
  letter-spacing: 8px;
}

h2 {
  font-size: 22px;
}

p {
  color: var(--muted);
  margin: 0 0 10px;
}
</style>
