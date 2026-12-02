<template>
  <div class="publish-page">
    <div class="page-head">
      <h1 class="page-title">发布招募</h1>
      <el-radio-group v-model="form.recruitType" size="large">
        <el-radio-button value="normal">普通招募</el-radio-button>
        <el-radio-button value="explore">探索式</el-radio-button>
      </el-radio-group>
    </div>

    <el-alert
      v-if="form.recruitType === 'explore'"
      type="info"
      :closable="false"
      show-icon
      class="explore-tip"
      title="探索式招募：目的地、行程草案、封面图在揭晓前均不对外公开；标题请勿包含具体地名。"
    />

    <el-form label-position="top" class="publish-form">
      <!-- 基础信息 -->
      <section class="card-panel">
        <h2 class="section-title">基础信息</h2>
        <el-form-item label="标题" required>
          <el-input v-model="form.title" maxlength="100" show-word-limit placeholder="给招募起个标题" />
        </el-form-item>

        <el-form-item label="封面图 URL">
          <el-input v-model="form.coverUrl" placeholder="粘贴图片地址（可选）" />
          <span v-if="form.recruitType === 'explore'" class="field-tip">探索式封面揭晓前不对外公开</span>
        </el-form-item>

        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="介绍一下这次旅行（可选）" />
        </el-form-item>

        <el-form-item label="主题标签">
          <el-checkbox-group v-model="form.tagIds" class="tag-cloud">
            <el-checkbox v-for="t in tags" :key="t.id" :value="t.id">{{ t.name }}</el-checkbox>
          </el-checkbox-group>
        </el-form-item>
      </section>

      <!-- 目的地 -->
      <section class="card-panel">
        <h2 class="section-title">目的地</h2>
        <el-form-item :label="form.recruitType === 'explore' ? '目的地（不对外公开）' : '目的地'" required>
          <div class="place-picker">
            <el-input :model-value="form.destinationName" placeholder="点击选择目的地" readonly @click="openPlaceDialog" />
            <el-button @click="openPlaceDialog">选择</el-button>
          </div>
        </el-form-item>
      </section>

      <!-- 时间与人数 -->
      <section class="card-panel">
        <h2 class="section-title">时间与人数</h2>
        <div class="grid-2">
          <el-form-item label="出发日期" required>
            <el-date-picker v-model="form.startDate" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" style="width: 100%" />
          </el-form-item>
          <el-form-item label="结束日期" required>
            <el-date-picker v-model="form.endDate" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" style="width: 100%" />
          </el-form-item>
        </div>

        <el-form-item label="天数">
          <el-input-number v-model="form.days" :min="1" :controls="false" placeholder="自动计算" style="width: 100%" />
          <span class="field-tip">留空则按起止日期自动计算</span>
        </el-form-item>

        <div class="grid-2">
          <el-form-item label="名额" required>
            <el-input-number v-model="form.quota" :min="1" style="width: 100%" />
          </el-form-item>
          <el-form-item label="递补确认时限（小时）">
            <el-input-number v-model="form.backupConfirmHours" :min="6" :max="72" style="width: 100%" />
            <span class="field-tip">默认 24 小时</span>
          </el-form-item>
        </div>

        <el-form-item label="招募截止时间" required>
          <el-date-picker
            v-model="form.recruitDeadline"
            type="datetime"
            value-format="YYYY-MM-DDTHH:mm:ss"
            placeholder="早于出发日期"
            style="width: 100%"
          />
        </el-form-item>
      </section>

      <!-- 预算 -->
      <section class="card-panel">
        <h2 class="section-title">预算与费用</h2>
        <el-form-item label="预算区间（元/人）">
          <div class="range-inputs">
            <el-input-number v-model="form.budgetMin" :min="0" :controls="false" placeholder="下限" style="width: 100%" />
            <span class="range-sep">~</span>
            <el-input-number v-model="form.budgetMax" :min="0" :controls="false" placeholder="上限" style="width: 100%" />
          </div>
        </el-form-item>
        <el-form-item label="费用说明">
          <el-input v-model="form.budgetDesc" placeholder="是否含交通住宿、费用如何分摊（可选）" />
        </el-form-item>
      </section>

      <!-- 同行要求 -->
      <section class="card-panel">
        <h2 class="section-title">同行要求（可不填）</h2>
        <div class="grid-3">
          <el-form-item label="性别偏好">
            <el-select v-model="form.genderReq" placeholder="不限" clearable>
              <el-option label="仅男生" value="仅男生" />
              <el-option label="仅女生" value="仅女生" />
            </el-select>
          </el-form-item>
          <el-form-item label="年龄段">
            <el-select v-model="form.ageReq" placeholder="不限" clearable>
              <el-option label="18-25 岁" value="18-25岁" />
              <el-option label="25-35 岁" value="25-35岁" />
              <el-option label="35 岁以上" value="35岁以上" />
            </el-select>
          </el-form-item>
          <el-form-item label="体力要求">
            <el-select v-model="form.fitnessReq" placeholder="不限" clearable>
              <el-option label="轻松" value="轻松" />
              <el-option label="适中" value="适中" />
              <el-option label="较高" value="较高" />
            </el-select>
          </el-form-item>
        </div>
      </section>

      <!-- 行程草案 -->
      <section class="card-panel">
        <div class="section-head">
          <h2 class="section-title">行程草案</h2>
          <el-switch v-model="attachDraft" active-text="附草案" />
        </div>

        <template v-if="attachDraft">
          <div v-for="(day, di) in draftDays" :key="day.dayIndex" class="draft-day">
            <div class="day-head">
              <span class="day-label">第 {{ day.dayIndex }} 天</span>
              <el-input v-model="day.title" placeholder="当天标题（可选）" class="day-title-input" />
              <el-button size="small" text type="danger" @click="removeDay(di)">删除本天</el-button>
            </div>

            <div v-for="(item, ii) in day.items" :key="ii" class="day-item">
              <el-input v-model="item.name" placeholder="地点名称" class="item-name" />
              <el-select v-model="item.itemType" class="item-type" placeholder="类型">
                <el-option label="交通" value="traffic" />
                <el-option label="住宿" value="hotel" />
                <el-option label="餐饮" value="meal" />
                <el-option label="景点" value="spot" />
                <el-option label="其他" value="other" />
              </el-select>
              <el-input v-model="item.remark" placeholder="备注（可选）" class="item-remark" />
              <el-button size="small" text type="danger" @click="removeItem(di, ii)">删</el-button>
            </div>
            <el-button size="small" @click="addItem(di)">+ 添加地点</el-button>
          </div>

          <el-button size="small" class="add-day-btn" @click="addDay">+ 添加一天</el-button>
        </template>
        <p v-else class="muted">不附草案，成团后由成员共同规划行程。</p>
      </section>

      <!-- 提交 -->
      <div class="actions">
        <el-button size="large" @click="submit(false)">保存草稿</el-button>
        <el-button size="large" type="primary" :loading="submitting" @click="submit(true)">提交审核</el-button>
      </div>
    </el-form>

    <!-- 目的地选择弹窗 -->
    <el-dialog v-model="placeDialog" title="选择目的地" width="90%" :style="{ maxWidth: '560px' }">
      <div class="place-search">
        <el-input v-model="placeKeyword" placeholder="输入景点名称或城市" clearable @keyup.enter="searchPlaces" />
        <el-button type="primary" @click="searchPlaces">搜索</el-button>
      </div>
      <div v-loading="placeLoading" class="place-list">
        <div
          v-for="p in places"
          :key="p.id"
          class="place-row"
          :class="{ active: form.destinationId === p.id }"
          @click="pickPlace(p)"
        >
          <div class="place-name">{{ p.name }}</div>
          <div class="place-sub">{{ p.city }} · {{ placeTypeText(p.placeType) }}</div>
        </div>
        <el-empty v-if="!placeLoading && places.length === 0" description="未找到地点" />
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, watch, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { createRecruit, listTags } from '../api/recruit'
import { searchPlaces as searchPlacesApi } from '../api/place'

const router = useRouter()

const tags = ref([])
const submitting = ref(false)

const form = reactive({
  recruitType: 'normal',
  title: '',
  description: '',
  coverUrl: '',
  destinationId: null,
  destinationName: '',
  tagIds: [],
  startDate: '',
  endDate: '',
  days: null,
  quota: 1,
  recruitDeadline: '',
  backupConfirmHours: 24,
  budgetMin: null,
  budgetMax: null,
  budgetDesc: '',
  genderReq: '',
  ageReq: '',
  fitnessReq: ''
})

// 行程草案
const attachDraft = ref(false)
const draftDays = ref([])

// 目的地选择器
const placeDialog = ref(false)
const placeKeyword = ref('')
const places = ref([])
const placeLoading = ref(false)

// 天数自动计算
watch(
  () => [form.startDate, form.endDate],
  ([s, e]) => {
    if (s && e && e >= s) {
      const days = Math.round((new Date(e) - new Date(s)) / 86400000) + 1
      form.days = days
    }
  }
)

// 附草案开关：打开时按天数初始化
watch(attachDraft, (on) => {
  if (on && draftDays.value.length === 0) {
    initDraftDays()
  }
})

function initDraftDays() {
  const n = form.days && form.days > 0 ? form.days : 1
  draftDays.value = []
  for (let i = 1; i <= n; i++) {
    draftDays.value.push({ dayIndex: i, title: '', items: [] })
  }
}

function addDay() {
  const next = draftDays.value.length + 1
  draftDays.value.push({ dayIndex: next, title: '', items: [] })
}

function removeDay(di) {
  draftDays.value.splice(di, 1)
  draftDays.value.forEach((d, i) => (d.dayIndex = i + 1))
}

function addItem(di) {
  draftDays.value[di].items.push({ name: '', itemType: 'spot', remark: '' })
}

function removeItem(di, ii) {
  draftDays.value[di].items.splice(ii, 1)
}

function openPlaceDialog() {
  placeDialog.value = true
  if (places.value.length === 0) searchPlaces()
}

async function searchPlaces() {
  placeLoading.value = true
  try {
    const res = await searchPlacesApi({ name: placeKeyword.value || undefined, pageNum: 1, pageSize: 20 })
    const page = res.data || {}
    places.value = page.records || []
  } catch (e) {
    places.value = []
    ElMessage.error(e.message || '地点搜索失败')
  } finally {
    placeLoading.value = false
  }
}

function pickPlace(p) {
  form.destinationId = p.id
  form.destinationName = p.name
  placeDialog.value = false
}

function placeTypeText(t) {
  const map = { traffic: '交通', hotel: '住宿', meal: '餐饮', spot: '景点', other: '其他' }
  return map[t] || t
}

function validate() {
  if (!form.title.trim()) return '请填写标题'
  if (!form.destinationId) return '请选择目的地'
  if (!form.startDate) return '请选择出发日期'
  if (!form.endDate) return '请选择结束日期'
  if (form.endDate < form.startDate) return '结束日期不能早于出发日期'
  if (!form.recruitDeadline) return '请选择招募截止时间'
  if (form.recruitDeadline >= form.startDate + 'T00:00:00') return '招募截止时间必须早于出发日期'
  if (form.budgetMin != null && form.budgetMax != null && form.budgetMax < form.budgetMin)
    return '预算上限不能低于下限'
  return null
}

function buildPayload(submitNow) {
  return {
    recruitType: form.recruitType,
    title: form.title.trim(),
    description: form.description || null,
    coverUrl: form.coverUrl || null,
    destinationId: form.destinationId,
    draftItinerary: attachDraft.value ? { days: draftDays.value } : null,
    budgetMin: form.budgetMin,
    budgetMax: form.budgetMax,
    budgetDesc: form.budgetDesc || null,
    days: form.days,
    startDate: form.startDate,
    endDate: form.endDate,
    recruitDeadline: form.recruitDeadline,
    quota: form.quota,
    backupConfirmHours: form.backupConfirmHours,
    genderReq: form.genderReq || null,
    ageReq: form.ageReq || null,
    fitnessReq: form.fitnessReq || null,
    tagIds: form.tagIds,
    submitNow
  }
}

async function submit(submitNow) {
  const err = validate()
  if (err) {
    ElMessage.warning(err)
    return
  }
  submitting.value = true
  try {
    const res = await createRecruit(buildPayload(submitNow))
    ElMessage.success(submitNow ? '已提交审核' : '草稿已保存')
    // 跳到详情页（探索式详情对团主也会脱敏，这里仅跳列表提示）
    router.push('/')
  } catch (e) {
    ElMessage.error(e.message || '发布失败')
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  try {
    const res = await listTags()
    tags.value = (res.data || []).filter((t) => t.tagType === 'theme')
  } catch (e) {
    tags.value = []
  }
})
</script>

<style scoped>
.publish-page {
  max-width: 720px;
  margin: 0 auto;
  padding: 16px;
}

.page-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
  flex-wrap: wrap;
  gap: 12px;
}

.page-title {
  font-size: 20px;
  font-weight: 600;
  margin: 0;
}

.explore-tip {
  margin-bottom: 16px;
}

.card-panel {
  background: #fff;
  border-radius: 8px;
  padding: 16px;
  margin-bottom: 16px;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06);
}

.section-title {
  font-size: 16px;
  font-weight: 600;
  margin: 0 0 14px;
  padding-left: 8px;
  border-left: 3px solid #409eff;
}

.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
}

.section-head .section-title {
  margin-bottom: 0;
}

.field-tip {
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
  display: block;
}

.tag-cloud {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 16px;
}

.grid-2 {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 16px;
}

.grid-3 {
  display: grid;
  grid-template-columns: 1fr 1fr 1fr;
  gap: 0 16px;
}

.place-picker {
  display: flex;
  gap: 8px;
  width: 100%;
}

.range-inputs {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
}

.range-sep {
  color: #909399;
}

.actions {
  display: flex;
  gap: 12px;
  justify-content: flex-end;
  margin-top: 4px;
}

/* 草案编辑器 */
.draft-day {
  border: 1px solid #ebeef5;
  border-radius: 8px;
  padding: 12px;
  margin-bottom: 12px;
}

.day-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}

.day-label {
  font-weight: 600;
  white-space: nowrap;
}

.day-title-input {
  flex: 1;
}

.day-item {
  display: flex;
  gap: 6px;
  margin-bottom: 8px;
  flex-wrap: wrap;
}

.item-name {
  flex: 1;
  min-width: 120px;
}

.item-type {
  width: 90px;
}

.item-remark {
  flex: 1;
  min-width: 120px;
}

.add-day-btn {
  margin-top: 4px;
}

.muted {
  color: #909399;
  font-size: 13px;
  margin: 0;
}

/* 地点选择器 */
.place-search {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
}

.place-list {
  max-height: 320px;
  overflow-y: auto;
  min-height: 80px;
}

.place-row {
  padding: 10px 12px;
  border-radius: 6px;
  cursor: pointer;
  margin-bottom: 6px;
}

.place-row:hover {
  background: #f5f7fa;
}

.place-row.active {
  background: #ecf5ff;
}

.place-name {
  font-weight: 600;
  font-size: 14px;
}

.place-sub {
  font-size: 12px;
  color: #909399;
  margin-top: 2px;
}

@media (max-width: 768px) {
  .grid-2,
  .grid-3 {
    grid-template-columns: 1fr;
  }

  .day-item .item-type {
    width: 80px;
  }
}
</style>
