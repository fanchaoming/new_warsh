<template>
  <el-space wrap>
    <el-button @click="$router.push('/services')">返回用户首页</el-button>
  </el-space>

  <el-card
    v-for="item in notices"
    :key="item.id"
    style="margin-top: 16px; border-radius: 16px"
    shadow="hover"
  >
    <div style="display: flex; justify-content: space-between; align-items: start; gap: 12px">
      <el-tag>{{ item.type || '公告' }}</el-tag>
    </div>

    <div style="margin-top: 8px; font-size: 18px; font-weight: 500">{{ item.title }}</div>
    <div style="margin-top: 10px; color: #666">发布时间：{{ formatTime(item.publishTime) }}</div>
    <div style="margin-top: 12px; white-space: pre-wrap; line-height: 1.8">{{ item.summary }}</div>

    <div style="margin-top: 14px">
      <el-button type="primary" link @click="openDetail(item)">👉 查看详情按钮</el-button>
    </div>
  </el-card>

  <el-empty v-if="!notices.length" description="暂无公告" style="margin-top: 24px" />

  <el-dialog v-model="detailVisible" title="公告详情" width="680px">
    <h3>{{ current.title }}</h3>
    <p style="color: #888">标签：{{ current.type || '公告' }}</p>
    <p style="color: #888">发布时间：{{ formatTime(current.publishTime) }}</p>
    <div style="white-space: pre-wrap; line-height: 1.8; margin-top: 10px">{{ current.content }}</div>
  </el-dialog>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import request from '../utils/request'

const notices = ref([])
const detailVisible = ref(false)
const current = ref({})

const loadNotices = async () => {
  const res = await request.get('/notices')
  notices.value = res.data || []
}

const openDetail = (item) => {
  current.value = item
  detailVisible.value = true
}

const formatTime = (time) => {
  if (!time) return '-'
  return time.replace('T', ' ')
}

onMounted(loadNotices)
</script>
