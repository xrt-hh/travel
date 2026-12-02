<template>
  <div class="list-page">
    <!-- 顶栏：标题 + 搜索 -->
    <div class="topbar">
      <h1 class="page-title">结伴招募</h1>
      <el-input
        v-model="filters.keyword"
        class="search-input"
        placeholder="搜标题 / 描述 / 标签"
        clearable
        @keyup.enter="search"
        @clear="search"
      >
        <template #append>
          <el-button @click="search">搜索</el-button>
        </template>
      </el-input>

      <div class="top-actions">
        <el-button size="small" @click="router.push('/my-recruits')">我发布的</el-button>
        <el-button size="small" @click="router.push('/my-applications')">我的申请</el-button>
        <el-button size="small" @click="router.push('/favorites')">我的收藏</el-button>
        <el-button size="small" type="primary" @click="router.push('/publish')">发布招募</el-button>
      </div>
    </div>

    <!-- 筛选区 -->
    <div class="filters card-panel">
      <!-- 排序 -->
      <div class="filter-row">
        <span class="filter-label">排序</span>
        <el-radio-group v-model="filters.sort" size="small" @change="reload">
          <el-radio-button label="latest">最新发布</el-radio-button>
          <el-radio-button label="soonest">即将出发</el-radio-button>
          <el-radio-button label="hottest">最热门</el-radio-button>
        </el-radio-group>
      </div>

      <!-- 主题标签（多选 OR） -->
      <div class="filter-row">
        <span class="filter-label">标签</span>
        <el-checkbox-group v-model="filters.tagIds" class="tag-cloud" @change="reload">
          <el-checkbox v-for="t in themeTags" :key="t.id" :value="t.id">{{ t.name }}</el-checkbox>
        </el-checkbox-group>
      </div>

      <div class="filter-row filter-grid">
        <!-- 招募类型 -->
        <div class="filter-item">
          <span class="filter-label">类型</span>
          <el-select v-model="filters.recruitType" size="small" placeholder="全部" clearable @change="reload">
            <el-option label="普通" value="normal" />
            <el-option label="探索式" value="explore" />
          </el-select>
        </div>

        <!-- 出发日期区间 -->
        <div class="filter-item">
          <span class="filter-label">出发日期</span>
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            size="small"
            value-format="YYYY-MM-DD"
            range-separator="~"
            start-placeholder="开始"
            end-placeholder="结束"
            :clearable="true"
            @change="onDateChange"
          />
        </div>

        <!-- 天数区间 -->
        <div class="filter-item">
          <span class="filter-label">天数</span>
          <div class="range-inputs">
            <el-input-number v-model="filters.daysMin" size="small" :min="0" :controls="false" placeholder="最少" @change="reload" />
            <span class="range-sep">~</span>
            <el-input-number v-model="filters.daysMax" size="small" :min="0" :controls="false" placeholder="最多" @change="reload" />
          </div>
        </div>

        <!-- 预算区间 -->
        <div class="filter-item">
          <span class="filter-label">预算(元)</span>
          <div class="range-inputs">
            <el-input-number v-model="filters.budgetMin" size="small" :min="0" :controls="false" placeholder="下限" @change="reload" />
            <span class="range-sep">~</span>
            <el-input-number v-model="filters.budgetMax" size="small" :min="0" :controls="false" placeholder="上限" @change="reload" />
          </div>
        </div>

        <!-- 名额状态 -->
        <div class="filter-item">
          <span class="filter-label">名额</span>
          <el-select v-model="filters.quotaStatus" size="small" placeholder="全部" clearable @change="reload">
            <el-option label="仍有名额" value="available" />
            <el-option label="已满" value="full" />
          </el-select>
        </div>

        <div class="filter-item filter-actions">
          <el-button size="small" @click="reset">重置</el-button>
        </div>
      </div>
    </div>

    <!-- 卡片列表 -->
    <div v-loading="loading" class="cards">
      <el-empty v-if="!loading && list.length === 0" description="暂无招募，换个条件试试" />

      <div v-for="r in list" :key="r.id" class="recruit-card" @click="goDetail(r.id)">
        <!-- 封面 / 占位图 -->
        <div class="card-cover">
          <img v-if="r.coverUrl" :src="r.coverUrl" :alt="r.title" />
          <div v-else class="cover-placeholder" :class="{ explore: r.recruitType === 'explore' }">
            {{ r.recruitType === 'explore' ? '目的地未揭晓' : '暂无封面' }}
          </div>
          <span class="type-badge" :class="r.recruitType">{{ r.recruitType === 'explore' ? '探索式' : '普通' }}</span>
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
              <span :class="{ full: isFull(r) }">{{ quotaText(r) }}</span>
            </div>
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
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { listRecruits, listTags } from '../api/recruit'

const router = useRouter()

const themeTags = ref([])
const list = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 20
const loading = ref(false)
const dateRange = ref(null)

const filters = reactive({
  keyword: '',
  tagIds: [],
  recruitType: '',
  daysMin: null,
  daysMax: null,
  budgetMin: null,
  budgetMax: null,
  quotaStatus: '',
  sort: 'latest'
})

function buildParams() {
  return {
    pageNum: pageNum.value,
    pageSize,
    keyword: filters.keyword || undefined,
    tagIds: filters.tagIds.length ? filters.tagIds : undefined,
    recruitType: filters.recruitType || undefined,
    daysMin: filters.daysMin ?? undefined,
    daysMax: filters.daysMax ?? undefined,
    budgetMin: filters.budgetMin ?? undefined,
    budgetMax: filters.budgetMax ?? undefined,
    quotaStatus: filters.quotaStatus || undefined,
    sort: filters.sort
  }
}

async function fetchList() {
  loading.value = true
  try {
    const res = await listRecruits(buildParams())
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

function search() {
  pageNum.value = 1
  fetchList()
}

function reload() {
  pageNum.value = 1
  fetchList()
}

function onDateChange(val) {
  filters.startDateFrom = val && val[0] ? val[0] : null
  filters.startDateTo = val && val[1] ? val[1] : null
  reload()
}

function reset() {
  filters.keyword = ''
  filters.tagIds = []
  filters.recruitType = ''
  filters.daysMin = null
  filters.daysMax = null
  filters.budgetMin = null
  filters.budgetMax = null
  filters.quotaStatus = ''
  filters.sort = 'latest'
  dateRange.value = null
  filters.startDateFrom = null
  filters.startDateTo = null
  pageNum.value = 1
  fetchList()
}

function goDetail(id) {
  router.push(`/recruits/${id}`)
}

function isFull(r) {
  const used = r.memberCount || 0
  return r.quota != null && used >= r.quota
}

function quotaText(r) {
  if (r.quota == null) return '不限'
  const used = r.memberCount || 0
  if (used >= r.quota) return '已满'
  return `剩 ${r.quota - used} 位`
}

function fmtBudget(r) {
  if (r.budgetMin == null && r.budgetMax == null) return '面议'
  if (r.budgetMin != null && r.budgetMax != null) return `${r.budgetMin}~${r.budgetMax}`
  if (r.budgetMin != null) return `${r.budgetMin} 起`
  return `${r.budgetMax} 内`
}

onMounted(async () => {
  fetchList()
  try {
    const res = await listTags()
    themeTags.value = (res.data || []).filter((t) => t.tagType === 'theme')
  } catch (e) {
    themeTags.value = []
  }
})
</script>

<style scoped>
.list-page {
  max-width: 960px;
  margin: 0 auto;
  padding: 16px;
}

.topbar {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 16px;
}

.page-title {
  font-size: 20px;
  font-weight: 600;
  margin: 0;
  white-space: nowrap;
}

.search-input {
  max-width: 320px;
}

.top-actions {
  display: flex;
  gap: 8px;
  margin-left: auto;
  flex-shrink: 0;
}

.card-panel {
  background: #fff;
  border-radius: 8px;
  padding: 12px 16px;
  margin-bottom: 16px;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06);
}

.filter-row {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  margin-bottom: 10px;
}

.filter-row:last-child {
  margin-bottom: 0;
}

.filter-label {
  flex-shrink: 0;
  width: 64px;
  color: #909399;
  font-size: 13px;
  line-height: 24px;
}

.tag-cloud {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 16px;
}

.filter-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
}

.filter-item {
  display: flex;
  align-items: center;
  gap: 8px;
}

.range-inputs {
  display: flex;
  align-items: center;
  gap: 4px;
}

.range-inputs .el-input-number {
  width: 90px;
}

.range-sep {
  color: #909399;
}

.filter-actions {
  margin-left: auto;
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

.meta-line .full {
  color: #f56c6c;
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

/* 移动端适配 */
@media (max-width: 768px) {
  .topbar {
    flex-direction: column;
    align-items: stretch;
    gap: 10px;
  }

  .search-input {
    max-width: none;
  }

  .top-actions {
    margin-left: 0;
    justify-content: flex-end;
  }

  .filter-row {
    flex-direction: column;
    gap: 6px;
  }

  .filter-label {
    width: auto;
  }

  .filter-grid {
    flex-direction: column;
    align-items: stretch;
  }

  .filter-item {
    flex-wrap: wrap;
  }

  .range-inputs .el-input-number {
    flex: 1;
    width: auto;
  }

  .filter-actions {
    margin-left: 0;
  }

  .cards {
    grid-template-columns: 1fr;
  }
}
</style>
