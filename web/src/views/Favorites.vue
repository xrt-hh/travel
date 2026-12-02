<template>
  <div class="fav-page">
    <div class="topbar">
      <h1 class="page-title">我的收藏</h1>
      <el-button size="small" @click="router.push('/')">返回列表</el-button>
    </div>

    <div v-loading="loading" class="cards">
      <el-empty v-if="!loading && list.length === 0" description="还没有收藏，去列表逛逛吧" />

      <div v-for="r in list" :key="r.id" class="fav-card">
        <div class="card-cover" @click="goDetail(r.id)">
          <img v-if="r.coverUrl" :src="r.coverUrl" :alt="r.title" />
          <div v-else class="cover-placeholder" :class="{ explore: r.recruitType === 'explore' }">
            {{ r.recruitType === 'explore' ? '目的地未揭晓' : '暂无封面' }}
          </div>
          <span class="type-badge" :class="r.recruitType">{{ r.recruitType === 'explore' ? '探索式' : '普通' }}</span>
        </div>

        <div class="card-body">
          <h3 class="card-title" @click="goDetail(r.id)">{{ r.title }}</h3>

          <div class="card-tags" v-if="r.tagNames && r.tagNames.length">
            <el-tag v-for="name in r.tagNames" :key="name" size="small" type="info">{{ name }}</el-tag>
          </div>

          <div class="card-meta">
            <div class="meta-line">
              <span class="meta-label">出发</span>
              <span>{{ r.startDate || '—' }} · {{ r.days }} 天</span>
            </div>
            <div class="meta-line">
              <span class="meta-label">预算</span>
              <span>¥{{ fmtBudget(r) }}</span>
            </div>
            <div class="meta-line">
              <span class="meta-label">状态</span>
              <span>{{ statusText(r) }}</span>
            </div>
          </div>

          <div class="card-footer">
            <span>{{ r.applicantCount || 0 }} 人报名</span>
            <el-button size="small" type="danger" text @click.stop="remove(r)">取消收藏</el-button>
          </div>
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
import { ElMessage, ElMessageBox } from 'element-plus'
import { listFavorites, unfavoriteRecruit } from '../api/recruit'

const router = useRouter()

const list = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 20
const loading = ref(false)

async function fetchList() {
  loading.value = true
  try {
    const res = await listFavorites({ pageNum: pageNum.value, pageSize })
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

async function remove(r) {
  try {
    await ElMessageBox.confirm(`确定取消收藏「${r.title}」吗？`, '提示', { type: 'warning' })
  } catch (e) {
    return
  }
  try {
    await unfavoriteRecruit(r.id)
    ElMessage.success('已取消收藏')
    // 若当前页删除后为空且不是第一页，则回退一页
    if (list.value.length === 1 && pageNum.value > 1) {
      pageNum.value -= 1
    }
    fetchList()
  } catch (e) {
    // 错误提示由 request.js 统一处理
  }
}

function goDetail(id) {
  router.push(`/recruits/${id}`)
}

function fmtBudget(r) {
  if (r.budgetMin == null && r.budgetMax == null) return '面议'
  if (r.budgetMin != null && r.budgetMax != null) return `${r.budgetMin}~${r.budgetMax}`
  if (r.budgetMin != null) return `${r.budgetMin} 起`
  return `${r.budgetMax} 内`
}

function statusText(r) {
  const map = {
    recruiting: '招募中',
    pending: '待审核',
    draft: '草稿',
    waiting: '等待成团',
    formed: '已成团',
    finished: '已结束',
    failed: '未成团',
    cancelled: '已取消'
  }
  return map[r.status] || r.status || '—'
}

onMounted(fetchList)
</script>

<style scoped>
.fav-page {
  max-width: 960px;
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

.cards {
  min-height: 120px;
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 16px;
}

.fav-card {
  background: #fff;
  border-radius: 8px;
  overflow: hidden;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06);
}

.card-cover {
  position: relative;
  height: 150px;
  background: #f0f2f5;
  cursor: pointer;
}

.card-cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.cover-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #909399;
  font-size: 14px;
  background: linear-gradient(135deg, #eef0f4, #f7f8fa);
}

.cover-placeholder.explore {
  background: linear-gradient(135deg, #d6e4ff, #eef4ff);
  color: #5b7fc0;
}

.type-badge {
  position: absolute;
  top: 8px;
  left: 8px;
  padding: 2px 8px;
  border-radius: 4px;
  font-size: 12px;
  color: #fff;
}

.type-badge.normal {
  background: #409eff;
}

.type-badge.explore {
  background: #7b61ff;
}

.card-body {
  padding: 12px 14px;
}

.card-title {
  margin: 0 0 8px;
  font-size: 16px;
  font-weight: 600;
  cursor: pointer;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.card-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 10px;
}

.card-meta {
  font-size: 13px;
  color: #606266;
  line-height: 22px;
}

.meta-line {
  display: flex;
  gap: 8px;
}

.meta-label {
  color: #909399;
  flex-shrink: 0;
}

.card-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 10px;
  padding-top: 8px;
  border-top: 1px solid #f0f2f5;
  font-size: 12px;
  color: #909399;
}

.pager {
  display: flex;
  justify-content: center;
  margin-top: 20px;
}

@media (max-width: 768px) {
  .cards {
    grid-template-columns: 1fr;
  }
}
</style>
