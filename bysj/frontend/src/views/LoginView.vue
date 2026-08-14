<template>
  <el-row justify="center" style="margin-top: 80px">
    <el-col :span="8">
      <el-card>
        <h2 style="text-align: center">{{ isRegister ? '用户注册' : '用户登录' }}</h2>
        <el-form :model="form" label-width="80px">
          <el-form-item label="用户名">
            <el-input v-model="form.username" />
          </el-form-item>
          <el-form-item label="密码">
            <el-input v-model="form.password" type="password" show-password />
          </el-form-item>
          <el-form-item v-if="isRegister" label="角色">
            <el-select v-model="form.role" style="width: 100%">
              <el-option label="顾客" value="customer" />
              <el-option label="管理员" value="admin" />
            </el-select>
          </el-form-item>
          <el-form-item v-if="isRegister" label="手机号">
            <el-input v-model="form.phone" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" style="width: 100%" @click="submit">{{ isRegister ? '注册' : '登录' }}</el-button>
          </el-form-item>
          <el-form-item>
            <el-button link type="primary" @click="isRegister = !isRegister">
              {{ isRegister ? '已有账号，去登录' : '没有账号，去注册' }}
            </el-button>
          </el-form-item>
        </el-form>
      </el-card>
    </el-col>
  </el-row>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../stores/auth'
import request from '../utils/request'

const router = useRouter()
const auth = useAuthStore()
const isRegister = ref(false)

const form = reactive({
  username: '',
  password: '',
  role: 'customer',
  phone: ''
})

const submit = async () => {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入用户名和密码')
    return
  }

  if (isRegister.value) {
    await request.post('/auth/register', form)
    ElMessage.success('注册成功，请登录')
    isRegister.value = false
    return
  }

  const res = await request.post('/auth/login', {
    username: form.username,
    password: form.password
  })
  auth.setAuth(res.data)
  if (res.data.role === 'admin') {
    router.push('/admin/dashboard')
  } else {
    router.push('/services')
  }
}
</script>
