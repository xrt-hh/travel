<template>
  <div class="app-page">
    <div class="topbar">
      <h1 class="page-title">报名审批</h1>
      <el-button size="small" @click="router.back()">返回</el-button>
    </div>

    <div v-loading="loading" class="list">
      <el-empty v-if="!loading && list.length === 0" description="暂无报名申请" />

      <div v-for="a in list" :key="a.id" class="app-card">
        <div class="app-head">
          <span class="nick">{{ a.nickname || ('用户' + a.userId) }}</span>
          <span class="meta">{{ genderText(a.gender) }} {{ a.ageRange || '' }} {{ a.city || '' }}</span>
          <el-tag size="small" :type="statusType(a.status)">{{ statusText(a.status) }}</el-tag>
        </div>

        <div class="app-block">
          <div class="row-label">申请理由</div>
          <div class="reason">{{ a.reason }}</div>
        </div>
        <div v-if="a.extraPref" class="app-block">
          <div class="row-label">补充</div>
          <div class="reason">{{ a.extraPref }}</div>
        </div>
        <div v-if="a.queueNo" class="app-block">
          <span class="muted">候补第 {{ a.queueNo }} 位</span>
        </div>

        <div v-if="a.status === 'pending'" class="app-actions">
          <el-button size="small" type="primary" @click="approve(a)">通过</el-button>
          <el-button size="small" type="danger" @click="openReject(a)">拒绝</el-button>
        </div>
        <div v-else-if="a.status === 'rejected'" class="muted">已拒绝：{{ a.rejectReason }}</div>
      </div>
    </div>

    <el-dialog v-model="rejectVisible" title="拒绝理由" width="90%" :style="{ maxWidth: '420px' }">
      <el-input v-model="rejectReason" type="textarea" :rows="3" placeholder="填写拒绝理由，将通知申请人" />
      <template #footer>
        <el-button @click="rejectVisible = false">取消</el-button>
        <el-button type="danger" :loading="submitting" @click="submitReject">确认拒绝</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { listApplications, approveApplication, rejectApplication } from '../api/application'

const route = useRoute()
const router = useRouter()

const list = ref([])
const loading = ref(false)
const rejectVisible = ref(false)
const rejectReason = ref('')
const submitting = ref(false)
const current = ref(null)

async function fetchList() {
  loading.value = true
  try {
    const res = await listApplications(route.params.id)
    list.value = res.data || []
  } catch (e) {
    list.value = []
  } finally {
    loading.value = false
  }
}

async function approve(a) {
  try {
    await approveApplication(a.id)
    ElMessage.success('已通过')
    fetchList()
  } catch (e) {
    // 错误由 request.js 处理
  }
}

function openReject(a) {
  current.value = a
  rejectReason.value = ''
  rejectVisible.value = true
}

async function submitReject() {
  if (!rejectReason.value.trim()) {
    ElMessage.warning('请填写拒绝理由')
    return
  }
  submitting.value = true
  try {
    await rejectApplication(current.value.id, rejectReason.value.trim())
    ElMessage.success('已拒绝')
    rejectVisible.value = false
    fetchList()
  } catch (e) {
    // 错误由 request.js 处理
  } finally {
    submitting.value = false
  }
}

function genderText(g) {
  if (g === 1) return '男'
  if (g === 2) return '女'
  return ''
}

function statusText(s) {
  const map = {
    pending: '待审',
    approved: '已通过',
    rejected: '已拒绝',
    backup: '候补中',
    withdrawn: '已撤回',
    cancelled: '已取消'
  }
  return map[s] || s
}

function statusType(s) {
  if (s === 'approved') return 'success'
  if (s === 'rejected') return 'danger'
  if (s === 'backup') return 'warning'
  return 'info'
}

onMounted(fetchList)
</script>

<style scoped>
.app-page {
  max-width: 720px;
  margin: 0 auto;
  padding: 16px;
}

.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}

.page-title {
  font-size: 20px;
  font-weight: 600;
  margin: 0;
}

.app-card {
  background: #fff;
  border-radius: 8px;
  padding: 14px 16px;
  margin-bottom: 12px;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06);
}

.app-head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
}

.nick {
  font-size: 15px;
  font-weight: 600;
}

.meta {
  font-size: 12px;
  color: #909399;
  flex: 1;
}

.app-block {
  margin-bottom: 8px;
}

.row-label {
  font-size: 12px;
  color: #909399;
  margin-bottom: 4px;
}

.reason {
  font-size: 14px;
  color: #303133;
  white-space: pre-wrap;
}

.app-actions {
  display: flex;
  gap: 8px;
  justify-content: flex-end;
  margin-top: 10px;
}

.muted {
  color: #909399;
  font-size: 13px;
}
</style>
