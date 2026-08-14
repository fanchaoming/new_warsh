<template>
  <el-space wrap>
    <el-button type="primary" @click="$router.push('/admin/orders')">订单管理</el-button>
    <el-button type="primary" @click="$router.push('/admin/services')">服务管理</el-button>
    <el-button type="primary" @click="$router.push('/admin/notices')">公告管理</el-button>
    <el-button type="primary" @click="$router.push('/admin/users')">用户管理</el-button>
    <el-button @click="$router.push('/services')">顾客首页</el-button>
  </el-space>

  <el-card style="margin-top: 12px">
    <template #header>
      <div>订单状态分布</div>
    </template>
    <div ref="pieRef" style="height: 280px"></div>
    <p style="margin-top: 8px; color: #666">
      该图展示当前各订单状态占比，便于管理员快速了解订单处理进度与积压情况。
    </p>
  </el-card>

  <el-row :gutter="16" style="margin-top: 16px">
    <el-col :span="8">
      <el-card>
        <h3>今日订单数</h3>
        <h1>{{ stats.todayOrders || 0 }}</h1>
      </el-card>
    </el-col>
    <el-col :span="8">
      <el-card>
        <h3>本月订单总数</h3>
        <h1>{{ stats.monthOrders || 0 }}</h1>
      </el-card>
    </el-col>
  </el-row>
</template>

<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import request from '../utils/request'

const stats = ref({})
const pieRef = ref(null)
let chart = null

const renderPie = (distribution) => {
  if (!pieRef.value) return
  if (!chart) {
    chart = echarts.init(pieRef.value)
  }
  chart.setOption({
    tooltip: { trigger: 'item' },
    legend: { bottom: '0%' },
    series: [
      {
        name: '订单状态',
        type: 'pie',
        radius: ['40%', '70%'],
        data: [
          { value: distribution.pending || 0, name: '待处理' },
          { value: distribution.washing || 0, name: '洗涤中' },
          { value: distribution.wait_pickup || 0, name: '待取件' },
          { value: distribution.completed || 0, name: '已完成' }
        ]
      }
    ]
  })
}

const loadStats = async () => {
  const res = await request.get('/stats/summary')
  stats.value = res.data
}

const loadDistribution = async () => {
  const res = await request.get('/stats/order-status-distribution')
  await nextTick()
  renderPie(res.data || {})
}

const onResize = () => {
  if (chart) chart.resize()
}

onMounted(async () => {
  await loadStats()
  await loadDistribution()
  window.addEventListener('resize', onResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  if (chart) {
    chart.dispose()
    chart = null
  }
})
</script>

