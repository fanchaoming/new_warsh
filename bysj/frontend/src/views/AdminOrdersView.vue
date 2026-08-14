<!--<template>-->
<!--  <el-space wrap>-->
<!--    <el-select v-model="status" clearable placeholder="按状态筛选" style="width: 180px" @change="loadOrders">-->
<!--      <el-option label="待处理" value="pending" />-->
<!--      <el-option label="洗涤中" value="washing" />-->
<!--      <el-option label="待取件" value="wait_pickup" />-->
<!--      <el-option label="已完成" value="completed" />-->
<!--    </el-select>-->
<!--    <el-button type="primary" @click="loadOrders">刷新</el-button>-->
<!--    <el-button @click="$router.push('/admin/dashboard')">返回首页</el-button>-->
<!--  </el-space>-->

<!--  <el-table :data="list" style="margin-top: 16px" border>-->
<!--    <el-table-column prop="id" label="订单ID" width="90" />-->
<!--    <el-table-column prop="userId" label="顾客ID" width="90" />-->
<!--    <el-table-column prop="serviceId" label="服务ID" width="90" />-->
<!--    <el-table-column prop="totalPrice" label="金额" width="100" />-->
<!--    <el-table-column prop="status" label="当前状态" width="140" />-->
<!--    <el-table-column prop="updateTime" label="更新时间" />-->
<!--    <el-table-column label="操作" width="310">-->
<!--      <template #default="scope">-->
<!--        <el-button size="small" @click="$router.push(`/admin/orders/${scope.row.id}`)">详情</el-button>-->
<!--        <el-select-->
<!--          v-model="scope.row.status"-->
<!--          size="small"-->
<!--          style="width: 120px; margin-right: 8px"-->
<!--        >-->
<!--          <el-option label="待处理" value="pending" />-->
<!--          <el-option label="洗涤中" value="washing" />-->
<!--          <el-option label="待取件" value="wait_pickup" />-->
<!--          <el-option label="已完成" value="completed" />-->
<!--        </el-select>-->
<!--        <el-button size="small" type="success" @click="updateStatus(scope.row)">保存</el-button>-->
<!--      </template>-->
<!--    </el-table-column>-->
<!--  </el-table>-->
<!--</template>-->

<!--<script setup>-->
<!--import { onMounted, ref } from 'vue'-->
<!--import { ElMessage } from 'element-plus'-->
<!--import request from '../utils/request'-->

<!--const list = ref([])-->
<!--const status = ref('')-->

<!--const loadOrders = async () => {-->
<!--  const res = await request.get('/orders', { params: { status: status.value || undefined } })-->
<!--  list.value = res.data-->
<!--}-->

<!--const updateStatus = async (row) => {-->
<!--  await request.put(`/orders/${row.id}/status`, { status: row.status })-->
<!--  ElMessage.success('状态更新成功')-->
<!--  loadOrders()-->
<!--}-->

<!--onMounted(loadOrders)-->
<!--</script>-->
<template>
  <div>
    <el-space wrap style="margin-bottom: 16px">
      <el-input
          v-model="keyword"
          placeholder="搜索用户名/手机号/服务名"
          clearable
          style="width: 240px"
          @keyup.enter="handleSearch"
      />
      <el-select v-model="status" placeholder="全部状态" clearable style="width: 140px">
        <el-option label="待处理" value="pending" />
        <el-option label="洗涤中" value="washing" />
        <el-option label="待取件" value="wait_pickup" />
        <el-option label="已完成" value="completed" />
      </el-select>
      <el-button type="primary" @click="handleSearch">搜索</el-button>
      <el-button @click="handleReset">重置</el-button>
    </el-space>

    <el-table :data="list" border v-loading="loading">
      <el-table-column prop="id" label="订单ID" width="90" />
      <el-table-column prop="username" label="顾客" width="120" />
      <el-table-column prop="phone" label="手机号" width="140" />
      <el-table-column prop="serviceName" label="服务" width="140" />
      <el-table-column prop="totalPrice" label="金额" width="100" />
      <el-table-column prop="status" label="状态" width="140" />
      <el-table-column prop="createTime" label="下单时间" />
      <el-table-column label="操作" width="320">
        <template #default="{ row }">
          <el-button link type="primary" @click="$router.push(`/orders/${row.id}`)">详情</el-button>
          <el-select v-model="row.status" style="width: 110px">
            <el-option label="待处理" value="pending" />
            <el-option label="洗涤中" value="washing" />
            <el-option label="待取件" value="wait_pickup" />
            <el-option label="已完成" value="completed" />
          </el-select>
          <el-button link type="primary" @click="updateStatus(row)">保存</el-button>
        </template>
      </el-table-column>
      <template #empty>
        <el-empty description="没有匹配的订单" />
      </template>
    </el-table>

    <el-pagination
        style="margin-top: 16px; justify-content: flex-end"
        background
        layout="total, prev, pager, next, sizes"
        :total="total"
        :current-page="currentPage"
        :page-size="pageSize"
        :page-sizes="[10, 20, 50]"
        @current-change="handlePageChange"
        @size-change="handleSizeChange"
    />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../utils/request'

const list = ref([])
const total = ref(0)
const currentPage = ref(1)
const pageSize = ref(10)
const keyword = ref('')
const status = ref('')
const loading = ref(false)

const loadOrders = async () => {
  loading.value = true
  try {
    const res = await request.get('/orders', {
      params: {
        page: currentPage.value,
        size: pageSize.value,
        status: status.value || undefined,
        keyword: keyword.value || undefined
      }
    })
    list.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  currentPage.value = 1   // 搜索后回第 1 页
  loadOrders()
}

const handleReset = () => {
  keyword.value = ''
  status.value = ''
  handleSearch()
}

const handlePageChange = (page) => {
  currentPage.value = page
  loadOrders()
}

const handleSizeChange = (size) => {
  pageSize.value = size
  currentPage.value = 1   // 改每页条数后回第 1 页
  loadOrders()
}
//
// 好神奇这就有分页了，怎么实现的，我先知道底层细节，但是客户页面还是不分页，
const updateStatus = async (row) => {
  await request.put(`/orders/${row.id}/status`, { status: row.status })
  ElMessage.success('状态更新成功')
}
onMounted(loadOrders)
</script>
