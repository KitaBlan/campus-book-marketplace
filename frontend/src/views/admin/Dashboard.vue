<template>
  <div class="dashboard">
    <div class="stat-grid">
      <div v-for="card in cards" :key="card.label" class="stat-card">
        <div class="icon" :style="{ background: card.bg, color: card.color }">
          <el-icon :size="22"><component :is="card.icon" /></el-icon>
        </div>
        <div>
          <span>{{ card.label }}</span>
          <strong>{{ card.value }}</strong>
        </div>
      </div>
    </div>

    <div class="charts">
      <div class="chart-card">
        <div class="chart-head">
          <h3>{{ t('admin.dashboard.orderTrend') }}</h3>
          <span>{{ t('admin.dashboard.orderTrendSub') }}</span>
        </div>
        <div ref="lineRef" class="chart"></div>
      </div>
      <div class="chart-card">
        <div class="chart-head">
          <h3>{{ t('admin.dashboard.categoryDist') }}</h3>
          <span>{{ t('admin.dashboard.categoryDistSub') }}</span>
        </div>
        <div ref="pieRef" class="chart"></div>
      </div>
    </div>

    <div class="bottom">
      <div class="table-card">
        <div class="chart-head">
          <h3>{{ t('admin.dashboard.recentUsers') }}</h3>
          <el-button text size="small" @click="$router.push('/admin/users')">{{ t('admin.dashboard.allUsers') }}</el-button>
        </div>
        <el-table :data="stats.recentUsers || []" size="small">
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="username" :label="t('admin.dashboard.colUsername')" />
          <el-table-column prop="nickname" :label="t('admin.dashboard.colNickname')" />
          <el-table-column prop="createdAt" :label="t('admin.dashboard.colRegisteredAt')">
            <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
          </el-table-column>
        </el-table>
      </div>
      <div class="table-card todo">
        <div class="chart-head">
          <h3>{{ t('admin.dashboard.todos') }}</h3>
        </div>
        <div class="todo-item" @click="$router.push('/admin/books')">
          <el-icon><DocumentChecked /></el-icon>
          <div>
            <strong>{{ t('admin.dashboard.todoBooks', { count: stats.pendingBooks || 0 }) }}</strong>
            <span>{{ t('admin.dashboard.todoBooksSub') }}</span>
          </div>
          <el-icon><ArrowRight /></el-icon>
        </div>
        <div class="todo-item" @click="$router.push('/admin/after-sales')">
          <el-icon><ScaleToOriginal /></el-icon>
          <div>
            <strong>{{ t('admin.dashboard.todoAfterSales', { count: stats.pendingAfterSales || 0 }) }}</strong>
            <span>{{ t('admin.dashboard.todoAfterSalesSub') }}</span>
          </div>
          <el-icon><ArrowRight /></el-icon>
        </div>
        <div class="todo-item" @click="$router.push('/admin/reports')">
          <el-icon><Flag /></el-icon>
          <div>
            <strong>{{ t('admin.dashboard.todoReports', { count: stats.pendingReports || 0 }) }}</strong>
            <span>{{ t('admin.dashboard.todoReportsSub') }}</span>
          </div>
          <el-icon><ArrowRight /></el-icon>
        </div>
        <div class="todo-item" @click="$router.push('/admin/feedback')">
          <el-icon><ChatLineSquare /></el-icon>
          <div>
            <strong>{{ t('admin.dashboard.todoFeedback') }}</strong>
            <span>{{ t('admin.dashboard.todoFeedbackSub') }}</span>
          </div>
          <el-icon><ArrowRight /></el-icon>
        </div>
        <div class="todo-item" @click="$router.push('/admin/logs')">
          <el-icon><List /></el-icon>
          <div>
            <strong>{{ t('admin.dashboard.todoLogs') }}</strong>
            <span>{{ t('admin.dashboard.todoLogsSub') }}</span>
          </div>
          <el-icon><ArrowRight /></el-icon>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import * as echarts from 'echarts'
// echarts 6 更换了默认主题（坐标轴文字、图例间距等），这里注册官方提供的 v5 兼容主题，
// 保证升级后图表外观与 5.x 一致。
import 'echarts/theme/v5.js'
import api from '@/api'

const { t, locale } = useI18n()
const stats = ref({})
const lineRef = ref()
const pieRef = ref()
let lineChart = null
let pieChart = null

const cards = computed(() => [
  { label: t('admin.dashboard.cardUsers'), value: stats.value.userCount ?? 0, icon: 'User', bg: '#eaf2ef', color: '#2f6b5e' },
  { label: t('admin.dashboard.cardBooks'), value: stats.value.bookCount ?? 0, icon: 'Reading', bg: '#fdf4e3', color: '#a5761c' },
  { label: t('admin.dashboard.cardOrders'), value: stats.value.orderCount ?? 0, icon: 'Tickets', bg: '#eef3fb', color: '#3f6aa8' },
  { label: t('admin.dashboard.cardTodayOrders'), value: stats.value.todayOrders ?? 0, icon: 'Calendar', bg: '#f3efe7', color: '#7a5c2e' },
  { label: t('admin.dashboard.cardTotalAmount'), value: `¥${Number(stats.value.totalAmount || 0).toFixed(2)}`, icon: 'Money', bg: '#fbeceb', color: '#b04a47' },
  { label: t('admin.dashboard.cardPendingBooks'), value: stats.value.pendingBooks ?? 0, icon: 'DocumentChecked', bg: '#f1ecfa', color: '#6a4fa3' },
  { label: t('admin.dashboard.cardPendingAfterSales'), value: stats.value.pendingAfterSales ?? 0, icon: 'ScaleToOriginal', bg: '#fdf4e3', color: '#a5761c' },
  { label: t('admin.dashboard.cardPendingReports'), value: stats.value.pendingReports ?? 0, icon: 'Flag', bg: '#fbeceb', color: '#b04a47' }
])

function formatTime(v) {
  return v ? String(v).replace('T', ' ').slice(0, 16) : ''
}

function render() {
  if (lineRef.value) {
    lineChart = echarts.init(lineRef.value, 'v5')
    const trend = stats.value.orderTrend || []
    lineChart.setOption({
      grid: { left: 40, right: 20, top: 30, bottom: 30 },
      tooltip: { trigger: 'axis' },
      xAxis: { type: 'category', data: trend.map((t) => t.day), axisLine: { lineStyle: { color: '#ddd6c6' } } },
      yAxis: { type: 'value', minInterval: 1, splitLine: { lineStyle: { color: '#f0ede4' } } },
      series: [{
        type: 'line',
        smooth: true,
        data: trend.map((t) => t.count),
        symbolSize: 7,
        itemStyle: { color: '#2f6b5e' },
        lineStyle: { width: 3 },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(47,107,94,0.28)' },
            { offset: 1, color: 'rgba(47,107,94,0.02)' }
          ])
        }
      }]
    })
  }
  if (pieRef.value) {
    pieChart = echarts.init(pieRef.value, 'v5')
    const dist = (stats.value.categoryDistribution || []).slice(0, 8)
    pieChart.setOption({
      tooltip: { trigger: 'item' },
      legend: { bottom: 0, textStyle: { color: '#6d7b85', fontSize: 11 } },
      color: ['#2f6b5e', '#4f8a5b', '#d99a2b', '#c0504d', '#6a4fa3', '#3f6aa8', '#8c6b4f', '#7d9c94'],
      series: [{
        type: 'pie',
        radius: ['42%', '68%'],
        center: ['50%', '44%'],
        avoidLabelOverlap: true,
        itemStyle: { borderColor: '#fff', borderWidth: 2 },
        label: { show: false },
        data: dist.map((d) => ({ name: d.name, value: d.value }))
      }]
    })
  }
}

function resize() {
  lineChart?.resize()
  pieChart?.resize()
}

onMounted(async () => {
  stats.value = await api.adminStats()
  render()
  window.addEventListener('resize', resize)
})

watch(locale, () => {
  if (lineChart) { lineChart.dispose(); lineChart = null }
  if (pieChart) { pieChart.dispose(); pieChart = null }
  render()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', resize)
  lineChart?.dispose()
  pieChart?.dispose()
})
</script>

<style scoped>
.stat-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
  gap: 16px;
}

.stat-card {
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 14px;
  padding: 18px;
  display: flex;
  align-items: center;
  gap: 14px;
}

.stat-card .icon {
  width: 46px;
  height: 46px;
  border-radius: 12px;
  display: grid;
  place-items: center;
}

.stat-card span {
  display: block;
  font-size: 12px;
  color: var(--muted);
  margin-bottom: 4px;
}

.stat-card strong {
  font-size: 22px;
}

.charts {
  display: grid;
  grid-template-columns: 1.6fr 1fr;
  gap: 16px;
  margin-top: 18px;
}

.chart-card,
.table-card {
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 14px;
  padding: 18px 20px;
}

.chart-head {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  margin-bottom: 10px;
}

.chart-head h3 {
  font-size: 15px;
}

.chart-head span {
  font-size: 11px;
  color: var(--muted);
}

.chart {
  height: 290px;
}

.bottom {
  display: grid;
  grid-template-columns: 1.4fr 1fr;
  gap: 16px;
  margin-top: 18px;
}

.todo-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 10px;
  border-bottom: 1px dashed var(--line);
  cursor: pointer;
}

.todo-item:last-child {
  border-bottom: none;
}

.todo-item > .el-icon:first-child {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: var(--brand-soft);
  color: var(--brand);
  display: grid;
  place-items: center;
}

.todo-item div {
  flex: 1;
}

.todo-item strong {
  display: block;
  font-size: 13px;
}

.todo-item span {
  font-size: 11px;
  color: var(--muted);
}

@media (max-width: 1100px) {
  .charts,
  .bottom {
    grid-template-columns: 1fr;
  }
}
</style>
