<template>
  <div class="myapp-page">
    <div class="topbar">
      <h1 class="page-title">我的申请</h1>
      <el-button size="small" @click="router.push('/')">返回列表</el-button>
    </div>

    <div v-loading="loading" class="list">
      <el-empty v-if="!loading && list.length === 0" description="还没有报名申请" />

      <div v-for="a in list" :key="a.id" class="app-card" @click="goDetail(a.recruitId)">
        <div class="app-head">
          <span class="title">{{ a.recruitTitle || ('招募 #' + a.recruitId) }}</span>
          <el-tag size="small" :type="statusType(a.status)">{{ statusText(a.status) }}</el-tag>
        </div>
        <div class="reason">{{ a.reason }}</div>
        <div class="meta">
          <span v-if="a.queueNo" class="warn">候补第 {{ a.queueNo }} 位</span>
          <span v-if="a.rejectReason" class="danger">拒绝理由：{{ a.rejectReason }}</span>
          <span>{{ a.createdAt ? a.createdAt.replace('T', ' ').slice(0, 16) : '' }}</span>
        </div>
      </div>
    </div>

    <div class="pager" v-if="total > 0">
      <el-pagination
        v-model:current-page="pageNum"
        :page-size="pageSize"
        :total="total"
        layout="prev, pager, next"
        background
        @current-change="fetchList"
      />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { listMyApplications } from '../api/application'

const router = useRouter()

const list = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 20
const loading = ref(false)

async function fetchList() {
  loading.value = true
  try {
    const res = await listMyApplications({ pageNum: pageNum.value, pageSize })
    const page = res.data || {}
    list.value = page.records || []
    total.value = page.total || 0
  } catch (e) {
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function goDetail(id) {
  router.push(`/recruits/${id}`)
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
.myapp-page {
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
  cursor: pointer;
}

.app-head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
}

.title {
  font-size: 15px;
  font-weight: 600;
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.reason {
  font-size: 14px;
  color: #303133;
  margin-bottom: 8px;
  white-space: pre-wrap;
}

.meta {
  display: flex;
  gap: 12px;
  font-size: 12px;
  color: #909399;
}

.warn {
  color: #e6a23c;
}

.danger {
  color: #f56c6c;
}

.pager {
  display: flex;
  justify-content: center;
  margin-top: 20px;
}
</style>
