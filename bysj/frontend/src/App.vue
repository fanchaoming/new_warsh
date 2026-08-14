<template>
  <el-container style="min-height: 100vh">
    <el-header v-if="showHeader" style="display: flex; justify-content: space-between; align-items: center">
      <div>社区洗衣店订单管理系统</div>
      <div>
        <el-tag>{{ auth.user?.role || '-' }}</el-tag>
        <el-button style="margin-left: 12px" size="small" @click="logout">退出登录</el-button>
      </div>
    </el-header>
    <el-main>
      <router-view />
    </el-main>
  </el-container>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from './stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const showHeader = computed(() => route.path !== '/login' && auth.token)

const logout = () => {
  auth.clearAuth()
  router.push('/login')
}
</script>
