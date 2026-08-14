<template>
  <el-space wrap>
    <el-button type="primary" @click="openCreate">新增公告</el-button>
    <el-button @click="$router.push('/admin/dashboard')">返回首页</el-button>
  </el-space>

  <el-table :data="notices" border style="margin-top: 16px">
    <el-table-column prop="id" label="ID" width="80" />
    <el-table-column prop="title" label="标题" min-width="220" />
    <el-table-column prop="type" label="标签/类型" width="140" />
    <el-table-column prop="publishTime" label="发布时间" min-width="180" />
    <el-table-column prop="summary" label="内容摘要" min-width="260" show-overflow-tooltip />
    <el-table-column label="操作" width="230">
      <template #default="scope">
        <el-button size="small" @click="openDetail(scope.row)">详情</el-button>
        <el-button size="small" type="primary" @click="openEdit(scope.row)">编辑</el-button>
        <el-button size="small" type="danger" @click="remove(scope.row.id)">删除</el-button>
      </template>
    </el-table-column>
  </el-table>

  <el-dialog v-model="formVisible" :title="form.id ? '编辑公告' : '新增公告'" width="720px">
    <el-form :model="form" label-width="90px">
      <el-form-item label="标题">
        <el-input v-model="form.title" maxlength="100" />
      </el-form-item>
      <el-form-item label="标签/类型">
        <el-input v-model="form.type" maxlength="30" placeholder="如：系统公告/活动通知" />
      </el-form-item>
      <el-form-item label="发布时间">
        <el-date-picker
          v-model="form.publishTime"
          type="datetime"
          value-format="YYYY-MM-DDTHH:mm:ss"
          placeholder="选择发布时间"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="内容摘要">
        <el-input v-model="form.summary" type="textarea" :rows="3" maxlength="200" />
      </el-form-item>
      <el-form-item label="详细内容">
        <el-input v-model="form.content" type="textarea" :rows="7" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="formVisible = false">取消</el-button>
      <el-button type="primary" @click="submit">保存</el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="detailVisible" title="公告详情" width="700px">
    <h3>{{ current.title }}</h3>
    <p style="color: #888">标签：{{ current.type || '公告' }}</p>
    <p style="color: #888">发布时间：{{ formatTime(current.publishTime) }}</p>
    <div style="white-space: pre-wrap; line-height: 1.8; margin-top: 10px">{{ current.content }}</div>
  </el-dialog>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../utils/request'

const notices = ref([])
const detailVisible = ref(false)
const formVisible = ref(false)
const current = ref({})
const form = reactive({
  id: null,
  title: '',
  type: '',
  publishTime: '',
  summary: '',
  content: ''
})

const loadNotices = async () => {
  const res = await request.get('/notices')
  notices.value = res.data || []
}

const openDetail = (row) => {
  current.value = row
  detailVisible.value = true
}

const openCreate = () => {
  form.id = null
  form.title = ''
  form.type = ''
  form.publishTime = ''
  form.summary = ''
  form.content = ''
  formVisible.value = true
}

const openEdit = (row) => {
  form.id = row.id
  form.title = row.title
  form.type = row.type || ''
  form.publishTime = row.publishTime
  form.summary = row.summary || ''
  form.content = row.content || ''
  formVisible.value = true
}

const submit = async () => {
  if (!form.title || !form.summary || !form.content) {
    ElMessage.warning('请填写标题、摘要和详细内容')
    return
  }
  if (form.id) {
    await request.put(`/notices/${form.id}`, form)
  } else {
    await request.post('/notices', form)
  }
  ElMessage.success('保存成功')
  formVisible.value = false
  loadNotices()
}

const remove = async (id) => {
  await ElMessageBox.confirm('确认删除该公告吗？', '提示', { type: 'warning' })
  await request.delete(`/notices/${id}`)
  ElMessage.success('删除成功')
  loadNotices()
}

const formatTime = (time) => {
  if (!time) return '-'
  return time.replace('T', ' ')
}

onMounted(loadNotices)
</script>
