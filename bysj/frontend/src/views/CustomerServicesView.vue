<template>
  <el-space wrap>
    <el-button type="primary" @click="$router.push('/my-orders')">我的订单</el-button>
    <el-button @click="$router.push('/profile')">个人信息</el-button>
    <el-button @click="$router.push('/notices')">公告中心</el-button>
    <el-button v-if="isAdmin" @click="$router.push('/admin/dashboard')">进入管理端</el-button>
  </el-space>

  <div style="margin-top: 16px">
    <swiper
      :modules="[Autoplay, Pagination]"
      :slides-per-view="1"
      :loop="true"
      :autoplay="{ delay: 3000, disableOnInteraction: false }"
      :pagination="{ clickable: true }"
      style="width: 100%; max-width: 960px; margin: 0 auto"
    >
      <swiper-slide v-for="item in slides" :key="item.id">
        <div style="text-align: center; padding: 8px 0">
          <h3 style="margin-bottom: 12px">{{ item.title }}</h3>
          <img
            :src="item.image"
            :alt="item.title"
            style="width: 960px; max-width: 100%; height: 320px; object-fit: cover; border-radius: 8px"
          />
        </div>
      </swiper-slide>
    </swiper>
  </div>

  <el-row :gutter="16" style="margin-top: 16px">
    <el-col v-for="item in list" :key="item.id" :span="8">
      <el-card>
        <template #header>
          <div style="display: flex; justify-content: space-between">
            <span>{{ item.name }}</span>
            <span>￥{{ item.price }}</span>
          </div>
        </template>
        <p>{{ item.description }}</p>
        <el-button type="primary" @click="createOrder(item.id)">下单</el-button>
      </el-card>
    </el-col>
  </el-row>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../stores/auth'
import request from '../utils/request'
import { Swiper, SwiperSlide } from 'swiper/vue'
import { Autoplay, Pagination } from 'swiper/modules'
import 'swiper/css'
import 'swiper/css/pagination'

const auth = useAuthStore()
const list = ref([])
const isAdmin = computed(() => auth.user?.role === 'admin')
const slides = ref([
  {
    id: 1,
    title: '欢迎来到社区洗衣店，今日下单更省心',
    image: 'https://images.unsplash.com/photo-1582735689369-4fe89db7114c?q=80&w=1600&auto=format&fit=crop'
  },
  {
    id: 2,
    title: '专业清洗与护理，让衣物焕然一新',
    image: 'https://images.unsplash.com/photo-1626806787461-102c1bfaaea1?q=80&w=1600&auto=format&fit=crop'
  },
  {
    id: 3,
    title: '支持订单追踪，随时查看洗衣进度',
    image: 'https://images.unsplash.com/photo-1604335399105-a0c585fd81a1?q=80&w=1600&auto=format&fit=crop'
  }
])

const loadServices = async () => {
  const res = await request.get('/services')
  list.value = res.data
}

const createOrder = async (serviceId) => {
  await request.post('/orders', { serviceId })
  ElMessage.success('下单成功')
}

onMounted(loadServices)
</script>


