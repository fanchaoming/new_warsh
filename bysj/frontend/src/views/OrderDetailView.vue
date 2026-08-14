<template>
  <el-space wrap>
    <el-button @click="goBack">返回</el-button>
  </el-space>

  <el-card style="margin-top: 16px" v-loading="loading">
    <template #header>
      <div style="display: flex; justify-content: space-between; align-items: center">
        <span>订单详情</span>
        <el-tag>{{ detail.status || '-' }}</el-tag>
      </div>
    </template>

    <el-descriptions :column="2" border>
      <el-descriptions-item label="订单ID">{{ detail.id }}</el-descriptions-item>
      <el-descriptions-item label="订单金额">￥{{ detail.totalPrice }}</el-descriptions-item>
      <el-descriptions-item label="下单时间">{{ detail.createTime }}</el-descriptions-item>
      <el-descriptions-item label="更新时间">{{ detail.updateTime }}</el-descriptions-item>
      <el-descriptions-item label="服务ID">{{ detail.serviceId }}</el-descriptions-item>
      <el-descriptions-item label="服务名称">{{ detail.serviceName }}</el-descriptions-item>
      <el-descriptions-item label="服务描述" :span="2">{{ detail.serviceDescription }}</el-descriptions-item>
      <el-descriptions-item v-if="isAdmin" label="顾客ID">{{ detail.userId }}</el-descriptions-item>
      <el-descriptions-item v-if="isAdmin" label="顾客用户名">{{ detail.username }}</el-descriptions-item>
      <el-descriptions-item v-if="isAdmin" label="顾客手机号" :span="2">{{ detail.phone }}</el-descriptions-item>
    </el-descriptions>
  </el-card>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import request from '../utils/request'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const detail = ref({})
const loading = ref(false)
const isAdmin = computed(() => auth.user?.role === 'admin')

const loadDetail = async () => {
  loading.value = true
  try {
    const res = await request.get(`/orders/${route.params.id}`)
    detail.value = res.data || {}
  } finally {
    loading.value = false
  }
}

const goBack = () => {
  router.push(isAdmin.value ? '/admin/orders' : '/my-orders')
}

onMounted(loadDetail)
</script>
