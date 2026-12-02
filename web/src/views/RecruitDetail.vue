<template>
  <div class="detail-page" v-loading="loading">
    <template v-if="detail">
      <!-- 概览段 -->
      <section class="card-panel overview">
        <div class="cover">
          <img v-if="detail.coverUrl" :src="detail.coverUrl" :alt="detail.title" />
          <div v-else class="cover-placeholder" :class="{ explore: isExplore }">
            {{ isExplore && !revealed ? '目的地未揭晓' : '暂无封面' }}
          </div>
        </div>

        <div class="overview-main">
          <div class="title-row">
            <h1 class="title">{{ detail.title }}</h1>
            <span class="type-badge" :class="detail.recruitType">
              {{ detail.recruitType === 'explore' ? '探索式' : '普通' }}
            </span>
            <el-button
              class="fav-btn"
              size="small"
              :type="detail.favorited ? 'warning' : 'default'"
              :loading="favoriting"
              @click.stop="toggleFavorite"
            >
              {{ detail.favorited ? '已收藏' : '收藏' }}
            </el-button>
          </div>

          <div class="tags" v-if="detail.tagNames && detail.tagNames.length">
            <el-tag v-for="name in detail.tagNames" :key="name" size="small" type="info">{{ name }}</el-tag>
          </div>

          <el-descriptions :column="2" size="small" border>
            <el-descriptions-item label="出发日期">
              {{ detail.startDate || '—' }} ~ {{ detail.endDate || '—' }}
            </el-descriptions-item>
            <el-descriptions-item label="天数">{{ detail.days }} 天</el-descriptions-item>
            <el-descriptions-item label="预算">{{ fmtBudget() }}</el-descriptions-item>
            <el-descriptions-item label="名额">{{ quotaText() }}</el-descriptions-item>
            <el-descriptions-item label="浏览">{{ detail.viewCount || 0 }}</el-descriptions-item>
            <el-descriptions-item label="状态">{{ statusText() }}</el-descriptions-item>
          </el-descriptions>

          <div class="apply-bar">
            <span v-if="isOwner" class="muted">这是你发起的招募</span>
            <el-button
              v-else
              type="primary"
              :disabled="detail.status !== 'recruiting'"
              @click="openApply"
            >
              {{ applyLabel }}
            </el-button>
          </div>
        </div>
      </section>

      <!-- 行程段 -->
      <section class="card-panel section">
        <h2 class="section-title">行程</h2>
        <div class="section-body">
          <div class="row">
            <span class="row-label">目的地</span>
            <span>{{ destinationText() }}</span>
          </div>
          <div class="row">
            <span class="row-label">行程草案</span>
            <div class="itinerary">
              <pre v-if="draftVisible">{{ draftText }}</pre>
              <span v-else class="muted">{{ isExplore && !revealed ? '行程草案暂未揭晓' : '暂无行程草案，成团后由成员共建' }}</span>
            </div>
          </div>
        </div>
      </section>

      <!-- 说明段 -->
      <section class="card-panel section">
        <h2 class="section-title">说明</h2>
        <div class="section-body">
          <div class="row">
            <span class="row-label">描述</span>
            <p class="desc">{{ detail.description || '（发起人未填写描述）' }}</p>
          </div>
          <div class="row">
            <span class="row-label">同行要求</span>
            <div class="reqs">
              <span>性别：{{ detail.genderReq || '不限' }}</span>
              <span>年龄段：{{ detail.ageReq || '不限' }}</span>
              <span>体力：{{ detail.fitnessReq || '不限' }}</span>
            </div>
          </div>
        </div>
      </section>
    </template>

    <el-empty v-else-if="!loading" description="招募不存在或已删除" />

    <!-- 报名弹窗 -->
    <el-dialog v-model="applyVisible" title="报名申请" width="90%" :style="{ maxWidth: '420px' }">
      <el-form label-position="top">
        <el-form-item label="申请理由（50 字内，必填）">
          <el-input
            v-model="applyForm.reason"
            type="textarea"
            :rows="3"
            maxlength="50"
            show-word-limit
            placeholder="为什么想去、时间是否确定"
          />
        </el-form-item>
        <el-form-item label="同行偏好补充（选填）">
          <el-input
            v-model="applyForm.extraPref"
            type="textarea"
            :rows="2"
            placeholder="如：不抽烟、可自驾等"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="applyVisible = false">取消</el-button>
        <el-button type="primary" :loading="applying" @click="submitApply">提交申请</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, reactive, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getRecruitDetail, favoriteRecruit, unfavoriteRecruit } from '../api/recruit'
import { applyRecruit } from '../api/application'
import { useUserStore } from '../store'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const detail = ref(null)
const loading = ref(false)
const favoriting = ref(false)
const applyVisible = ref(false)
const applying = ref(false)
const applyForm = reactive({ reason: '', extraPref: '' })

const isOwner = computed(() => {
  return detail.value && userStore.user && detail.value.ownerId === userStore.user.id
})
const isFull = computed(() => {
  const d = detail.value
  if (!d || d.quota == null) return false
  return (d.memberCount || 0) >= d.quota
})
const applyLabel = computed(() => {
  if (isFull.value) {
    const wait = (detail.value.applicantCount || 0) - (detail.value.memberCount || 0)
    return `加入候补（当前 ${wait > 0 ? wait : 0} 人候补）`
  }
  return '报名'
})

function openApply() {
  if (!userStore.isLoggedIn) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  applyForm.reason = ''
  applyForm.extraPref = ''
  applyVisible.value = true
}

async function submitApply() {
  if (!applyForm.reason.trim()) {
    ElMessage.warning('请填写申请理由')
    return
  }
  applying.value = true
  try {
    await applyRecruit(detail.value.id, {
      reason: applyForm.reason.trim(),
      extraPref: applyForm.extraPref.trim()
    })
    ElMessage.success('申请已提交，等待团主审批')
    applyVisible.value = false
  } catch (e) {
    // 错误提示由 request.js 统一处理
  } finally {
    applying.value = false
  }
}

async function toggleFavorite() {
  if (!userStore.isLoggedIn) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  if (!detail.value) return
  favoriting.value = true
  try {
    if (detail.value.favorited) {
      await unfavoriteRecruit(detail.value.id)
      detail.value.favorited = false
    } else {
      await favoriteRecruit(detail.value.id)
      detail.value.favorited = true
    }
    ElMessage.success(detail.value.favorited ? '已收藏' : '已取消收藏')
  } catch (e) {
    // 错误提示由 request.js 统一处理
  } finally {
    favoriting.value = false
  }
}

const isExplore = computed(() => detail.value && detail.value.recruitType === 'explore')
const revealed = computed(() => (detail.value ? detail.value.revealed === 1 : true))
const draftVisible = computed(() => {
  if (!detail.value) return false
  // 探索式未揭晓 → 草案整体不可见；否则有草案就展示
  if (isExplore.value && !revealed.value) return false
  return !!detail.value.draftItinerary
})
const draftText = computed(() => {
  if (!detail.value || !detail.value.draftItinerary) return ''
  try {
    return JSON.stringify(detail.value.draftItinerary, null, 2)
  } catch (e) {
    return String(detail.value.draftItinerary)
  }
})

function fmtBudget() {
  const d = detail.value
  if (d.budgetMin == null && d.budgetMax == null) return '面议'
  if (d.budgetMin != null && d.budgetMax != null) return `¥${d.budgetMin} ~ ¥${d.budgetMax}`
  if (d.budgetMin != null) return `¥${d.budgetMin} 起`
  return `¥${d.budgetMax} 内`
}

function quotaText() {
  const d = detail.value
  if (d.quota == null) return '不限'
  return `${d.quota} 人`
}

function statusText() {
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
  return (detail.value && map[detail.value.status]) || detail.value.status || '—'
}

function destinationText() {
  const d = detail.value
  if (d.destinationName) return d.destinationName
  if (isExplore.value && !revealed.value) return '未揭晓'
  return '—'
}

async function load() {
  loading.value = true
  try {
    const id = route.params.id
    const res = await getRecruitDetail(id)
    detail.value = res.data || null
  } catch (e) {
    detail.value = null
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.detail-page {
  max-width: 860px;
  margin: 0 auto;
  padding: 16px;
}

.card-panel {
  background: #fff;
  border-radius: 8px;
  padding: 16px;
  margin-bottom: 16px;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06);
}

.overview {
  display: flex;
  gap: 16px;
}

.cover {
  width: 220px;
  height: 150px;
  flex-shrink: 0;
  border-radius: 8px;
  overflow: hidden;
  background: #f0f2f5;
}

.cover img {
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

.overview-main {
  flex: 1;
  min-width: 0;
}

.title-row {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
}

.title {
  font-size: 20px;
  font-weight: 600;
  margin: 0;
}

.fav-btn {
  margin-left: auto;
  flex-shrink: 0;
}

.apply-bar {
  margin-top: 14px;
  text-align: right;
}

.type-badge {
  padding: 2px 8px;
  border-radius: 4px;
  font-size: 12px;
  color: #fff;
  flex-shrink: 0;
}

.type-badge.normal {
  background: #409eff;
}

.type-badge.explore {
  background: #7b61ff;
}

.tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 12px;
}

.section-title {
  font-size: 16px;
  font-weight: 600;
  margin: 0 0 12px;
  padding-left: 8px;
  border-left: 3px solid #409eff;
}

.section-body {
  font-size: 14px;
  color: #303133;
}

.row {
  display: flex;
  gap: 12px;
  margin-bottom: 12px;
}

.row:last-child {
  margin-bottom: 0;
}

.row-label {
  flex-shrink: 0;
  width: 64px;
  color: #909399;
}

.desc {
  margin: 0;
  line-height: 1.6;
  white-space: pre-wrap;
}

.reqs {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
}

.itinerary pre {
  margin: 0;
  padding: 10px;
  background: #f7f8fa;
  border-radius: 6px;
  font-size: 12px;
  line-height: 1.5;
  overflow-x: auto;
  max-width: 100%;
}

.muted {
  color: #909399;
}

@media (max-width: 768px) {
  .overview {
    flex-direction: column;
  }

  .cover {
    width: 100%;
    height: 180px;
  }
}
</style>
