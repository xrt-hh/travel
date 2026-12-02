<template>
  <div class="mine-page">
    <div class="topbar">
      <h1 class="page-title">我发布的</h1>
      <el-button type="primary" size="small" @click="router.push('/publish')">发布招募</el-button>
    </div>

    <div v-loading="loading" class="cards">
      <el-empty v-if="!loading && list.length === 0" description="还没有发布过招募">
        <el-button type="primary" @click="router.push('/publish')">去发布</el-button>
      </el-empty>

      <div v-for="r in list" :key="r.id" class="recruit-card" @click="goDetail(r.id)">
        <!-- 封面 / 占位图 -->
        <div class="card-cover">
          <img v-if="r.coverUrl" :src="r.coverUrl" :alt="r.title" />
          <div v-else class="cover-placeholder" :class="{ explore: r.recruitType === 'explore' }">
            {{ r.recruitType === 'explore' ? '目的地未揭晓' : '暂无封面' }}
          </div>
          <span class="type-badge" :class="r.recruitType">{{ r.recruitType === 'explore' ? '探索式' : '普通' }}</span>
          <el-tag class="status-badge" :type="statusInfo(r.status).type" size="small" effect="dark">
            {{ statusInfo(r.status).text }}
          </el-tag>
        </div>

        <div class="card-body">
          <h3 class="card-title">{{ r.title }}</h3>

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
              <span class="meta-label">名额</span>
              <span>{{ r.memberCount || 0 }} / {{ r.quota == null ? '不限' : r.quota }}</span>
            </div>
          </div>

          <div class="reject-tip" v-if="r.rejectReason">
            驳回理由：{{ r.rejectReason }}
          </div>

          <div class="card-footer">
            <span>{{ r.applicantCount || 0 }} 人报名</span>
            <span>{{ r.viewCount || 0 }} 浏览</span>
          </div>
        </div>
      </div>
    </div>

    <!-- 分页 -->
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
import { listMine } from '../api/recruit'

const router = useRouter()

const list = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 20
const loading = ref(false)

// 招募 8 态中文映射（徽章文案 + 颜色）
const STATUS_MAP = {
  draft: { text: '草稿', type: 'info' },
  pending: { text: '待审核', type: 'warning' },
  recruiting: { text: '招募中', type: 'success' },
  waiting: { text: '候补中', type: 'primary' },
  formed: { text: '已成团', type: 'success' },
  finished: { text: '已结束', type: 'info' },
  failed: { text: '未成团', type: 'danger' },
  cancelled: { text: '已取消', type: 'info' }
}

function statusInfo(s) {
  return STATUS_MAP[s] || { text: s, type: 'info' }
}

async function fetchList() {
  loading.value = true
  try {
    const res = await listMine({ pageNum: pageNum.value, pageSize })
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

function fmtBudget(r) {
  if (r.budgetMin == null && r.budgetMax == null) return '面议'
  if (r.budgetMin != null && r.budgetMax != null) return `${r.budgetMin}~${r.budgetMax}`
  if (r.budgetMin != null) return `${r.budgetMin} 起`
  return `${r.budgetMax} 内`
}

onMounted(fetchList)
</script>

<style scoped>
.mine-page {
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

.recruit-card {
  background: #fff;
  border-radius: 8px;
  overflow: hidden;
  cursor: pointer;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06);
  transition: transform 0.15s, box-shadow 0.15s;
}

.recruit-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 4px 14px rgba(0, 0, 0, 0.1);
}

.card-cover {
  position: relative;
  height: 150px;
  background: #f0f2f5;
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

.status-badge {
  position: absolute;
  top: 8px;
  right: 8px;
}

.card-body {
  padding: 12px 14px;
}

.card-title {
  margin: 0 0 8px;
  font-size: 16px;
  font-weight: 600;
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

.reject-tip {
  margin-top: 10px;
  padding: 6px 8px;
  border-radius: 4px;
  background: #fdf0f0;
  color: #c45656;
  font-size: 12px;
  line-height: 18px;
}

.card-footer {
  display: flex;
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
