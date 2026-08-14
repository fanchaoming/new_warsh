<template>
  <el-space wrap>
    <el-button @click="$router.push('/services')">返回服务列表</el-button>
  </el-space>

  <el-table :data="list" style="margin-top: 16px" border>
    <el-table-column prop="id" label="订单ID" width="90" />
    <el-table-column prop="serviceId" label="服务ID" width="90" />
    <el-table-column prop="status" label="状态" />
    <el-table-column prop="totalPrice" label="金额" />
    <el-table-column prop="createTime" label="下单时间" />
    <el-table-column label="操作" width="220">
      <template #default="scope">
        <el-button size="small" @click="$router.push(`/orders/${scope.row.id}`)">查看详情</el-button>
        <el-button
          size="small"
          type="success"
          :disabled="scope.row.status !== 'wait_pickup'"
          @click="confirm(scope.row.id)"
        >
          确认取件
        </el-button>
      </template>
    </el-table-column>
  </el-table>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../utils/request'

const list = ref([])

const loadOrders = async () => {
  const res = await request.get('/orders/mine')
  list.value = res.data
}

const confirm = async (id) => {
  await request.post(`/orders/${id}/confirm`)
  ElMessage.success('确认取件成功')
  loadOrders()
}

onMounted(loadOrders)
</script>
