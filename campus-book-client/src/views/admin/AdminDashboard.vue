<template>
  <div class="admin-dashboard page-container">
    <h2 class="page-title">管理后台</h2>

    <div v-loading="loading">
      <el-row :gutter="[20, 20]" class="stats-row">
        <el-col :xs="12" :sm="8" :md="4" v-for="card in statCards" :key="card.label">
          <el-card shadow="hover" class="stat-card">
            <div class="stat-value">{{ card.value }}</div>
            <div class="stat-label">{{ card.label }}</div>
          </el-card>
        </el-col>
      </el-row>

      <el-row :gutter="20" class="chart-row">
        <el-col :md="12">
          <el-card class="chart-card">
            <template #header><span>近7天订单趋势</span></template>
            <div ref="orderChartRef" class="chart-box"></div>
          </el-card>
        </el-col>
        <el-col :md="12">
          <el-card class="chart-card">
            <template #header><span>分类分布</span></template>
            <div ref="categoryChartRef" class="chart-box"></div>
          </el-card>
        </el-col>
      </el-row>

      <el-card class="links-card">
        <template #header><span class="links-title">快捷管理</span></template>
        <div class="quick-links-list">
          <div v-for="link in quickLinks" :key="link.path" class="quick-link-item" @click="$router.push(link.path)">
            <el-icon :size="20"><component :is="link.icon" /></el-icon>
            <span>{{ link.label }}</span>
            <el-icon class="arrow-icon"><ArrowRight /></el-icon>
          </div>
        </div>
      </el-card>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, nextTick, watch } from 'vue'
import { getStatistics } from '@/api/admin'
import { User, Reading, Tickets, Setting, FolderOpened, ChatDotSquare, List, ArrowRight } from '@element-plus/icons-vue'

const loading = ref(false)
const stats = ref({})
const orderChartRef = ref(null)
const categoryChartRef = ref(null)
let orderChart = null
let categoryChart = null

const statCards = computed(() => [
  { label: '用户总数', value: stats.value.userCount || 0 },
  { label: '书籍总数', value: stats.value.bookCount || 0 },
  { label: '订单总数', value: stats.value.orderCount || 0 },
  { label: '今日订单', value: stats.value.todayOrderCount || 0 },
  { label: '交易总额', value: '¥' + (stats.value.totalAmount || 0) },
  { label: '待审核书籍', value: stats.value.pendingBooks || 0 }
])

const quickLinks = [
  { path: '/admin/users', label: '用户管理', icon: User },
  { path: '/admin/books', label: '书籍审核', icon: Reading },
  { path: '/admin/orders', label: '订单管理', icon: Tickets },
  { path: '/admin/categories', label: '分类管理', icon: FolderOpened },
  { path: '/admin/announcements', label: '公告管理', icon: ChatDotSquare },
  { path: '/admin/logs', label: '操作日志', icon: List },
  { path: '/admin/feedback', label: '反馈管理', icon: ChatDotSquare },
  { path: '/', label: '返回首页', icon: Setting }
]

watch(stats, () => nextTick(() => initCharts()), { deep: true })

onMounted(async () => {
  await fetchStats()
})

onUnmounted(() => {
  if (orderChart) { orderChart.dispose(); orderChart = null }
  if (categoryChart) { categoryChart.dispose(); categoryChart = null }
})

async function fetchStats() {
  loading.value = true
  try {
    const res = await getStatistics()
    stats.value = res.data || {}
  } catch {
    // use defaults
  } finally {
    loading.value = false
  }
}

function initCharts() {
  const echarts = window.echarts
  if (!echarts) return

  if (orderChart) { orderChart.dispose(); orderChart = null }
  if (categoryChart) { categoryChart.dispose(); categoryChart = null }

  const dailyOrders = stats.value.dailyOrders || []
  if (orderChartRef.value && dailyOrders.length > 0) {
    orderChart = echarts.init(orderChartRef.value)
    orderChart.setOption({
      tooltip: { trigger: 'axis' },
      grid: { left: 40, right: 20, top: 20, bottom: 30 },
      xAxis: { type: 'category', data: dailyOrders.map(d => d.date.slice(5)) },
      yAxis: { type: 'value', minInterval: 1 },
      series: [{ data: dailyOrders.map(d => d.count), type: 'line', smooth: true,
        areaStyle: { color: 'rgba(64,158,255,0.15)' }, itemStyle: { color: '#409eff' } }]
    })
  }

  const catDist = stats.value.categoryDistribution || []
  if (categoryChartRef.value && catDist.length > 0) {
    categoryChart = echarts.init(categoryChartRef.value)
    categoryChart.setOption({
      tooltip: { trigger: 'item' },
      series: [{
        type: 'pie', radius: ['40%', '70%'], center: ['50%', '55%'],
        data: catDist, label: { formatter: '{b}\n{d}%' },
        emphasis: { itemStyle: { shadowBlur: 10, shadowColor: 'rgba(0,0,0,0.3)' } }
      }]
    })
  }
}
</script>

<style scoped lang="scss">
.admin-dashboard { max-width: 1100px; margin: 0 auto; padding-top: 16px; }
.page-title { font-size: 22px; font-weight: 600; margin-bottom: 24px; }
.stats-row { margin-bottom: 24px; }
.stat-card { text-align: center; border-radius: 8px;
  .stat-value { font-size: 28px; font-weight: 700; color: var(--primary-color); margin-bottom: 6px; }
  .stat-label { font-size: 14px; color: var(--text-secondary); }
}
.chart-row { margin-bottom: 24px; }
.chart-card { border-radius: 8px; }
.chart-box { width: 100%; height: 300px; }
.links-card { border-radius: 8px; }
.links-title { font-size: 16px; font-weight: 600; }
.quick-links-list { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; }
.quick-link-item { display: flex; align-items: center; gap: 10px; padding: 14px 16px;
  border: 1px solid #ebeef5; border-radius: 8px; cursor: pointer; font-size: 14px;
  color: #303133; transition: all 0.2s; white-space: nowrap;
  &:hover { border-color: var(--primary-color); color: var(--primary-color); background: #ecf5ff; }
  .arrow-icon { margin-left: auto; color: #c0c4cc; font-size: 14px; }
}
@media (max-width: 768px) { .quick-links-list { grid-template-columns: repeat(2, 1fr); } }
@media (max-width: 480px) { .quick-links-list { grid-template-columns: 1fr; } }
</style>
