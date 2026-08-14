<template>
  <el-space wrap>
    <el-button @click="$router.push('/admin/dashboard')">返回首页</el-button>
  </el-space>

  <el-table :data="users" border style="margin-top: 16px">
    <el-table-column prop="id" label="用户ID" width="90" />
    <el-table-column prop="username" label="用户名" />
    <el-table-column prop="role" label="角色" width="120" />
    <el-table-column prop="phone" label="手机号" width="180" />
    <el-table-column prop="createTime" label="注册时间" min-width="180">
      <template #default="scope">
        {{ formatTime(scope.row.createTime) }}
      </template>
    </el-table-column>
  </el-table>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import request from '../utils/request'

const users = ref([])

const loadUsers = async () => {
  const res = await request.get('/users')
  users.value = res.data || []
}

const formatTime = (time) => {
  if (!time) return '-'
  return time.replace('T', ' ')
}

onMounted(loadUsers)
</script>
