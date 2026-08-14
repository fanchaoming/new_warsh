<template>
  <el-space wrap>
    <el-button type="primary" @click="openCreate">新增服务</el-button>
    <el-button @click="$router.push('/admin/dashboard')">返回首页</el-button>
  </el-space>

  <el-table :data="list" style="margin-top: 16px" border>
    <el-table-column prop="id" label="ID" width="80" />
    <el-table-column prop="name" label="服务名称" />
    <el-table-column prop="price" label="价格" width="120" />
    <el-table-column prop="description" label="描述" />
    <el-table-column label="操作" width="180">
      <template #default="scope">
        <el-button size="small" type="primary" @click="openEdit(scope.row)">编辑</el-button>
        <el-button size="small" type="danger" @click="remove(scope.row.id)">删除</el-button>
      </template>
    </el-table-column>
  </el-table>

  <el-dialog v-model="visible" :title="form.id ? '编辑服务' : '新增服务'" width="420px">
    <el-form :model="form" label-width="80px">
      <el-form-item label="名称">
        <el-input v-model="form.name" />
      </el-form-item>
      <el-form-item label="价格">
        <el-input-number v-model="form.price" :min="0" :precision="2" style="width: 100%" />
      </el-form-item>
      <el-form-item label="描述">
        <el-input v-model="form.description" type="textarea" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" @click="submit">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../utils/request'

const list = ref([])
const visible = ref(false)
const form = reactive({
  id: null,
  name: '',
  price: 0,
  description: ''
})

const loadServices = async () => {
  const res = await request.get('/services')
  list.value = res.data
}

const openCreate = () => {
  form.id = null
  form.name = ''
  form.price = 0
  form.description = ''
  visible.value = true
}

const openEdit = (row) => {
  form.id = row.id
  form.name = row.name
  form.price = row.price
  form.description = row.description
  visible.value = true
}

const submit = async () => {
  if (!form.name) {
    ElMessage.warning('请输入服务名称')
    return
  }

  if (form.id) {
    await request.put(`/services/${form.id}`, form)
  } else {
    await request.post('/services', form)
  }
  ElMessage.success('保存成功')
  visible.value = false
  loadServices()
}

const remove = async (id) => {
  await ElMessageBox.confirm('确定删除该服务吗？', '提示', { type: 'warning' })
  await request.delete(`/services/${id}`)
  ElMessage.success('删除成功')
  loadServices()
}

onMounted(loadServices)
</script>
