<template>
  <div class="admin-dashboard page-container">
    <div class="dashboard-header">
      <h2 class="page-title">管理后台</h2>
      <span class="dashboard-subtitle">系统数据概览</span>
    </div>

    <div v-loading="loading">
      <el-row :gutter="[20, 20]" class="stats-row">
        <el-col :xs="12" :sm="8" :md="8" v-for="card in statCards" :key="card.label">
          <div class="stat-card" :style="{ '--card-accent': card.color }">
            <div class="stat-icon-box">
              <el-icon :size="24"><component :is="card.icon" /></el-icon>
            </div>
            <div class="stat-body">
              <span class="stat-value">{{ card.value }}</span>
              <span class="stat-label">{{ card.label }}</span>
            </div>
          </div>
        </el-col>
      </el-row>

      <el-row :gutter="20" class="chart-row">
        <el-col :md="12">
          <div class="chart-card">
            <h3 class="chart-title">近7天订单趋势</h3>
            <div ref="orderChartRef" class="chart-box"></div>
          </div>
        </el-col>
        <el-col :md="12">
          <div class="chart-card">
            <h3 class="chart-title">分类分布</h3>
            <div ref="categoryChartRef" class="chart-box"></div>
          </div>
        </el-col>
      </el-row>

      <div class="links-section">
        <h3 class="section-label">快捷管理</h3>
        <div class="quick-links">
          <button v-for="link in quickLinks" :key="link.path" class="quick-link" @click="$router.push(link.path)">
            <el-icon :size="20"><component :is="link.icon" /></el-icon>
            <span>{{ link.label }}</span>
            <el-icon class="arrow"><ArrowRight /></el-icon>
          </button>
        </div>
      </div>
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
  { label: '用户总数', value: stats.value.userCount || 0, icon: User, color: '#6366f1' },
  { label: '书籍总数', value: stats.value.bookCount || 0, icon: Reading, color: '#8b5cf6' },
  { label: '订单总数', value: stats.value.orderCount || 0, icon: Tickets, color: '#f59e0b' },
  { label: '今日订单', value: stats.value.todayOrderCount || 0, icon: Tickets, color: '#10b981' },
  { label: '交易总额', value: '¥' + (stats.value.totalAmount || 0), icon: Tickets, color: '#ef4444' },
  { label: '待审核', value: stats.value.pendingBooks || 0, icon: Reading, color: '#f97316' }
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

onMounted(async () => { await fetchStats() })
onUnmounted(() => { if (orderChart) { orderChart.dispose(); orderChart = null } if (categoryChart) { categoryChart.dispose(); categoryChart = null } })

async function fetchStats() {
  loading.value = true
  try { const res = await getStatistics(); stats.value = res.data || {} } catch { /* use defaults */ }
  finally { loading.value = false }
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
      xAxis: { type: 'category', data: dailyOrders.map(d => d.date.slice(5)), axisLine: { lineStyle: { color: '#e2e8f0' } }, axisLabel: { color: '#94a3b8' } },
      yAxis: { type: 'value', minInterval: 1, splitLine: { lineStyle: { color: '#f1f5f9' } }, axisLabel: { color: '#94a3b8' } },
      series: [{ data: dailyOrders.map(d => d.count), type: 'line', smooth: true, lineStyle: { color: '#6366f1', width: 2.5 },
        areaStyle: { color: { type: 'linear', x: 0, y: 0, x2: 0, y2: 1, colorStops: [{ offset: 0, color: 'rgba(99,102,241,0.2)' }, { offset: 1, color: 'rgba(99,102,241,0.02)' }] } },
        itemStyle: { color: '#6366f1' }, symbol: 'circle', symbolSize: 6 }]
    })
  }

  const catDist = stats.value.categoryDistribution || []
  if (categoryChartRef.value && catDist.length > 0) {
    categoryChart = echarts.init(categoryChartRef.value)
    const colors = ['#6366f1', '#8b5cf6', '#a855f7', '#f59e0b', '#10b981', '#ef4444', '#3b82f6', '#ec4899', '#06b6d4', '#84cc16']
    categoryChart.setOption({
      tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
      color: colors,
      series: [{ type: 'pie', radius: ['45%', '75%'], center: ['50%', '55%'],
        data: catDist, label: { color: '#64748b', formatter: '{b}' },
        emphasis: { itemStyle: { shadowBlur: 16, shadowColor: 'rgba(0,0,0,0.15)' } } }]
    })
  }
}
</script>

<style scoped lang="scss">
.admin-dashboard { max-width: 1100px; margin: 0 auto; padding-top: 16px; }

.dashboard-header { margin-bottom: 28px;
  .page-title { font-size: 24px; font-weight: 800; margin-bottom: 4px; }
  .dashboard-subtitle { font-size: 14px; color: var(--text-secondary); }
}

.stats-row { margin-bottom: 28px; }

.stat-card {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 24px;
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  border: 1px solid var(--border-color);
  box-shadow: var(--shadow-sm);
  transition: all 0.3s;
  position: relative;
  overflow: hidden;

  &::after {
    content: '';
    position: absolute;
    top: 0; left: 0;
    width: 4px; height: 100%;
    background: var(--card-accent);
    border-radius: 0 2px 2px 0;
  }

  &:hover {
    transform: translateY(-2px);
    box-shadow: var(--shadow-lg);
  }
}

.stat-icon-box {
  width: 48px; height: 48px;
  border-radius: var(--radius-md);
  background: color-mix(in srgb, var(--card-accent) 10%, transparent);
  color: var(--card-accent);
  display: flex; align-items: center; justify-content: center;
  flex-shrink: 0;
}

.stat-body { display: flex; flex-direction: column; }

.stat-value { font-size: 26px; font-weight: 800; color: var(--text-primary); line-height: 1; }
.stat-label { font-size: 13px; color: var(--text-secondary); margin-top: 4px; }

.chart-row { margin-bottom: 28px; }

.chart-card {
  background: var(--bg-white);
  border-radius: var(--radius-lg);
  padding: 24px;
  border: 1px solid var(--border-color);
  box-shadow: var(--shadow-sm);
  margin-bottom: 20px;
}

.chart-title { font-size: 16px; font-weight: 700; margin-bottom: 16px; }
.chart-box { width: 100%; height: 300px; }

.section-label { font-size: 16px; font-weight: 700; margin-bottom: 16px; }

.quick-links {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
}

.quick-link {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 16px 18px;
  border: 1px solid var(--border-color);
  border-radius: var(--radius-md);
  background: var(--bg-white);
  cursor: pointer;
  font-size: 14px;
  font-weight: 500;
  color: var(--text-regular);
  transition: all 0.25s;
  font-family: inherit;

  &:hover {
    border-color: var(--primary);
    color: var(--primary);
    background: rgba(99, 102, 241, 0.04);
    box-shadow: var(--shadow-md);
  }

  .arrow { margin-left: auto; color: var(--text-placeholder); transition: color 0.2s; }
  &:hover .arrow { color: var(--primary); }
}

@media (max-width: 768px) {
  .stat-card { padding: 18px 16px; }
  .stat-value { font-size: 22px; }
  .quick-links { grid-template-columns: repeat(2, 1fr); }
}

@media (max-width: 480px) {
  .quick-links { grid-template-columns: 1fr; }
}
</style>
