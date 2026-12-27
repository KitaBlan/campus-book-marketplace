<template>
  <footer class="app-footer">
    <div class="footer-inner">
      <div class="brand">
        <div class="mark"><el-icon :size="20"><Reading /></el-icon></div>
        <div>
          <strong>{{ t('shell.brand') }}</strong>
          <p>{{ t('footer.slogan') }}</p>
        </div>
      </div>
      <div class="links">
        <router-link to="/books">{{ t('nav.books') }}</router-link>
        <router-link to="/publish">{{ t('nav.publish') }}</router-link>
        <router-link to="/feedback">{{ t('footer.feedback') }}</router-link>
        <router-link to="/login">{{ t('footer.login') }}</router-link>
      </div>
      <div class="meta">
        <p>{{ t('footer.school') }}</p>
        <p>{{ t('footer.program') }}</p>
        <p class="copy">{{ t('footer.copyright') }}</p>
      </div>
    </div>
  </footer>
</template>

<script setup>
import { useI18n } from 'vue-i18n'

const { t } = useI18n()
</script>

<style scoped>
.app-footer {
  background: #22322f;
  color: #cfdcd7;
  margin-top: 40px;
}

.footer-inner {
  max-width: 1200px;
  margin: 0 auto;
  padding: 36px 20px;
  display: flex;
  gap: 40px;
  justify-content: space-between;
  flex-wrap: wrap;
}

.brand {
  display: flex;
  gap: 12px;
  align-items: flex-start;
}

.mark {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.1);
  display: grid;
  place-items: center;
  color: #e8c37a;
}

.brand strong {
  font-size: 17px;
  letter-spacing: 2px;
  color: #fff;
}

.brand p {
  margin: 6px 0 0;
  font-size: 13px;
  color: #9fb3ac;
}

.links {
  display: flex;
  gap: 26px;
  font-size: 14px;
  align-items: flex-start;
}

.links a:hover {
  color: #e8c37a;
}

.meta {
  font-size: 12px;
  color: #8fa49d;
  line-height: 1.8;
  text-align: right;
}

.meta p {
  margin: 0;
}

.copy {
  margin-top: 6px !important;
  color: #6f857e;
}
</style>
