<template>
  <el-space wrap>
    <el-button @click="$router.push('/services')">返回首页</el-button>
  </el-space>

  <el-card style="margin-top: 16px; max-width: 680px">
    <template #header>
      <div>个人信息</div>
    </template>

    <el-form :model="form" label-width="90px">
      <el-form-item label="用户名">
        <el-input v-model="form.username" disabled />
      </el-form-item>
      <el-form-item label="角色">
        <el-input v-model="form.role" disabled />
      </el-form-item>
      <el-form-item label="注册时间">
        <el-input v-model="form.createTime" disabled />
      </el-form-item>
      <el-form-item label="手机号">
        <el-input v-model="form.phone" placeholder="请输入手机号" />
      </el-form-item>
      <el-form-item label="新密码">
        <el-input v-model="form.newPassword" show-password type="password" placeholder="不修改可留空" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="save">保存修改</el-button>
      </el-form-item>
    </el-form>
  </el-card>
</template>

<script setup>
import { onMounted, reactive } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../utils/request'

const form = reactive({
  username: '',
  role: '',
  createTime: '',
  phone: '',
  newPassword: ''
})

const loadProfile = async () => {
  const res = await request.get('/users/me')
  const data = res.data || {}
  form.username = data.username || ''
  form.role = data.role || ''
  form.createTime = data.createTime ? data.createTime.replace('T', ' ') : ''
  form.phone = data.phone || ''
}

const save = async () => {
  await request.put('/users/me', {
    phone: form.phone,
    newPassword: form.newPassword
  })
  ElMessage.success('个人信息更新成功')
  form.newPassword = ''
  loadProfile()
}

onMounted(loadProfile)
</script>
