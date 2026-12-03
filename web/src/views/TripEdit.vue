<template>
  <div class="trip-edit">
    <div class="header">
      <el-button size="small" @click="goBack">返回</el-button>
      <h1 class="title">{{ trip ? trip.title : '行程' }}</h1>
      <el-button v-if="trip" size="small" @click="openVersionHistory">版本历史</el-button>
      <el-button v-if="trip" type="success" size="small" @click="openSaveVersion">保存版本</el-button>
      <el-button v-if="trip" type="primary" size="small" @click="openAddDay">+ 添加一天</el-button>
    </div>

    <el-empty v-if="!loading && !trip" description="行程不存在或无权访问" />

    <div v-else v-loading="loading" class="days">
      <div v-for="day in trip.days" :key="day.id" class="day-card">
        <div class="day-header">
          <span class="day-index">Day {{ day.dayIndex }}</span>
          <span class="day-title">{{ day.title || '未命名' }}</span>
          <div class="day-actions">
            <el-button size="small" @click="openEditDay(day)">编辑</el-button>
            <el-button size="small" type="danger" @click="removeDay(day)">删天</el-button>
          </div>
        </div>
        <div v-if="day.remark" class="day-remark">{{ day.remark }}</div>

        <draggable
          v-model="day.items"
          item-key="id"
          handle=".drag-handle"
          class="items"
          @end="onReorder(day)"
        >
          <template #item="{ element }">
            <div class="item-row">
              <span class="drag-handle">⋮⋮</span>
              <div class="item-info">
                <div class="item-name">{{ element.name }}</div>
                <div class="item-meta">
                  <el-tag size="small">{{ typeText(element.itemType) }}</el-tag>
                  <span v-if="element.startTime">
                    {{ toHHmm(element.startTime) }}{{ element.endTime ? ' - ' + toHHmm(element.endTime) : '' }}
                  </span>
                  <span v-if="element.cost != null" class="cost">¥{{ element.cost }}</span>
                  <el-tag v-if="lockOfOther(day, element)" size="small" type="warning">
                    {{ lockOfOther(day, element).holderName }} 编辑中
                  </el-tag>
                </div>
                <div v-if="element.remark" class="item-remark">{{ element.remark }}</div>
              </div>
              <div class="item-actions">
                <el-button size="small" :disabled="!!lockOfOther(day, element)" @click="openEditItem(day, element)">编辑</el-button>
                <el-button size="small" type="danger" @click="removeItem(day, element)">删</el-button>
              </div>
            </div>
          </template>
        </draggable>

        <el-button class="add-item" size="small" @click="openAddItem(day)">+ 添加地点</el-button>
      </div>
    </div>

    <!-- 编辑天弹窗 -->
    <el-dialog v-model="dayDialog" title="编辑天" width="90%" :class="{ 'dialog-m': isMobile }">
      <el-form label-width="60px">
        <el-form-item label="标题">
          <el-input v-model="dayForm.title" placeholder="如 Day1 桂林市区" maxlength="64" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="dayForm.remark" type="textarea" :rows="2" maxlength="255" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dayDialog = false">取消</el-button>
        <el-button type="primary" @click="saveDay">保存</el-button>
      </template>
    </el-dialog>

    <!-- 编辑地点项弹窗 -->
    <el-dialog v-model="itemDialog" :title="itemForm.id ? '编辑地点' : '添加地点'" width="90%" :class="{ 'dialog-m': isMobile }" @close="onItemDialogClose">
      <el-form label-width="60px">
        <el-form-item label="名称" required>
          <el-input v-model="itemForm.name" placeholder="地点名称" maxlength="100">
            <template #append>
              <el-button @click="openPlacePicker">地点库</el-button>
            </template>
          </el-input>
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="itemForm.itemType" style="width: 100%">
            <el-option v-for="(t, k) in TYPE_MAP" :key="k" :label="t" :value="k" />
          </el-select>
        </el-form-item>
        <el-form-item label="时间">
          <div class="time-row">
            <el-time-picker v-model="itemForm.startTime" value-format="HH:mm" format="HH:mm" placeholder="开始" style="width: 48%" />
            <el-time-picker v-model="itemForm.endTime" value-format="HH:mm" format="HH:mm" placeholder="结束" style="width: 48%" />
          </div>
        </el-form-item>
        <el-form-item label="费用">
          <el-input-number v-model="itemForm.cost" :min="0" :controls="false" placeholder="元" style="width: 100%" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="itemForm.remark" type="textarea" :rows="2" maxlength="255" placeholder="门票、注意事项等" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="itemDialog = false">取消</el-button>
        <el-button type="primary" @click="saveItem">保存</el-button>
      </template>
    </el-dialog>

    <!-- 地点库选择弹窗 -->
    <el-dialog v-model="placeDialog" title="从地点库选择" width="90%" :class="{ 'dialog-m': isMobile }">
      <el-input v-model="placeKeyword" placeholder="搜索地点名称" clearable @keyup.enter="searchPlace" @clear="searchPlace">
        <template #append>
          <el-button @click="searchPlace">搜索</el-button>
        </template>
      </el-input>
      <div class="place-list">
        <div v-for="p in placeList" :key="p.id" class="place-row" @click="pickPlace(p)">
          <div class="place-name">{{ p.name }}</div>
          <div class="place-meta">{{ p.city }} · {{ typeText(p.placeType) }}</div>
        </div>
        <el-empty v-if="!placeList.length" description="无结果" :image-size="60" />
      </div>
    </el-dialog>

    <!-- 保存版本弹窗 -->
    <el-dialog v-model="versionDialog" title="保存版本" width="90%" :class="{ 'dialog-m': isMobile }">
      <el-input v-model="versionSummary" type="textarea" :rows="2" maxlength="255" placeholder="本次改动说明（可空）" />
      <template #footer>
        <el-button @click="versionDialog = false">取消</el-button>
        <el-button type="primary" @click="doSaveVersion">保存</el-button>
      </template>
    </el-dialog>

    <!-- 版本历史抽屉 -->
    <el-drawer v-model="versionDrawer" title="版本历史" size="90%">
      <div v-if="!versions.length" class="empty-tip">暂无版本</div>
      <div v-for="v in versions" :key="v.id" class="version-row">
        <div class="version-head">
          <span class="version-no">v{{ v.versionNo }}</span>
          <span class="version-summary">{{ v.changeSummary }}</span>
        </div>
        <div class="version-meta">{{ v.editorName }} · {{ fmtTime(v.createdAt) }}</div>
        <el-button v-if="v.versionNo > 1" size="small" class="diff-btn" @click="showDiff(v)">
          {{ diff && diff.toVersion === v.versionNo ? '收起对比' : '与上一版对比' }}
        </el-button>
        <div v-if="diff && diff.toVersion === v.versionNo" class="diff-box">
          <div v-for="d in diff.days" :key="d.dayIndex" class="diff-day">
            <div class="diff-day-title">Day {{ d.dayIndex }} · {{ statusText(d.status) }}</div>
            <div v-for="it in d.items" :key="it.name" class="diff-item">
              <span class="diff-status" :class="it.status">{{ statusText(it.status) }}</span>
              <span class="diff-name">{{ it.name }}</span>
              <span v-for="fc in it.fieldChanges" :key="fc.field" class="diff-field">
                {{ fc.field }}: {{ fmtVal(fc.from) }} → {{ fmtVal(fc.to) }}
              </span>
            </div>
          </div>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import draggable from 'vuedraggable'
import {
  getTripDetail, addDay, updateDay, deleteDay,
  addItem, updateItem, deleteItem, reorderItems,
  saveVersion, listVersions, diffVersions,
  acquireLock, heartbeatLock, releaseLock, listLocks
} from '../api/trip'
import { searchPlaces } from '../api/place'
import { useUserStore } from '../store'

const TYPE_MAP = { traffic: '交通', hotel: '住宿', meal: '餐饮', spot: '景点', other: '其他' }
const STATUS_MAP = { unchanged: '未变', added: '新增', removed: '删除', modified: '修改' }

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const trip = ref(null)
const loading = ref(false)

const dayDialog = ref(false)
const dayForm = reactive({ id: null, title: '', remark: '' })

const itemDialog = ref(false)
const itemForm = reactive({ id: null, dayId: null, name: '', itemType: 'other', startTime: null, endTime: null, remark: '', cost: null, placeId: null })

const placeDialog = ref(false)
const placeKeyword = ref('')
const placeList = ref([])

// 版本
const versionDialog = ref(false)
const versionSummary = ref('')
const versionDrawer = ref(false)
const versions = ref([])
const diff = ref(null)

// 编辑锁
const locks = ref([])
let editingLock = null // { lockId, timer }
let lockRefreshTimer = null

const isMobile = computed(() => window.innerWidth < 768)

function typeText(t) {
  return TYPE_MAP[t] || '其他'
}

function statusText(s) {
  return STATUS_MAP[s] || s
}

function fmtTime(s) {
  if (!s) return ''
  return String(s).replace('T', ' ').slice(0, 16)
}

function fmtVal(v) {
  return v === null || v === undefined || v === '' ? '空' : String(v)
}

function toHHmm(t) {
  if (!t) return ''
  return String(t).slice(0, 5)
}

// ==================== 加载 ====================

async function load() {
  loading.value = true
  try {
    const res = await getTripDetail(route.params.tripId)
    trip.value = res.data
    loadLocks()
  } catch (e) {
    ElMessage.error(e?.message || '加载失败')
  } finally {
    loading.value = false
  }
}

function goBack() {
  if (trip.value?.recruitId) {
    router.push(`/recruits/${trip.value.recruitId}`)
  } else {
    router.back()
  }
}

// ==================== 天 ====================

function openAddDay() {
  dayForm.id = null
  dayForm.title = ''
  dayForm.remark = ''
  dayDialog.value = true
}

function openEditDay(day) {
  dayForm.id = day.id
  dayForm.title = day.title || ''
  dayForm.remark = day.remark || ''
  dayDialog.value = true
}

async function saveDay() {
  try {
    if (dayForm.id) {
      const res = await updateDay(trip.value.id, dayForm.id, { title: dayForm.title, remark: dayForm.remark })
      const day = trip.value.days.find(d => d.id === dayForm.id)
      if (day) {
        day.title = res.data.title
        day.remark = res.data.remark
      }
    } else {
      const res = await addDay(trip.value.id, { title: dayForm.title, remark: dayForm.remark })
      trip.value.days.push({ ...res.data, items: [] })
    }
    dayDialog.value = false
    ElMessage.success('已保存')
  } catch (e) {
    ElMessage.error(e?.message || '保存失败')
  }
}

async function removeDay(day) {
  try {
    await ElMessageBox.confirm(`确定删除 Day ${day.dayIndex} 及其地点吗？`, '提示', { type: 'warning' })
  } catch (e) {
    return
  }
  try {
    await deleteDay(trip.value.id, day.id)
    trip.value.days = trip.value.days.filter(d => d.id !== day.id)
    ElMessage.success('已删除')
  } catch (e) {
    ElMessage.error(e?.message || '删除失败')
  }
}

// ==================== 地点项 ====================

function openAddItem(day) {
  itemForm.id = null
  itemForm.dayId = day.id
  itemForm.name = ''
  itemForm.itemType = 'other'
  itemForm.startTime = null
  itemForm.endTime = null
  itemForm.remark = ''
  itemForm.cost = null
  itemForm.placeId = null
  itemDialog.value = true
}

async function openEditItem(day, item) {
  // 编辑前先获取该时段编辑锁
  const slot = slotOf(item)
  try {
    const res = await acquireLock(trip.value.id, { dayId: day.id, timeSlot: slot })
    editingLock = { lockId: res.data.id, timer: null }
    startHeartbeat(res.data.id)
  } catch (e) {
    ElMessage.error(e?.message || '该时段已被占用')
    return
  }
  itemForm.id = item.id
  itemForm.dayId = day.id
  itemForm.name = item.name
  itemForm.itemType = item.itemType || 'other'
  itemForm.startTime = item.startTime
  itemForm.endTime = item.endTime
  itemForm.remark = item.remark || ''
  itemForm.cost = item.cost
  itemForm.placeId = item.placeId
  itemDialog.value = true
}

async function saveItem() {
  if (!itemForm.name) {
    ElMessage.warning('请填写地点名称')
    return
  }
  const payload = {
    dayId: itemForm.dayId,
    name: itemForm.name,
    itemType: itemForm.itemType,
    startTime: itemForm.startTime,
    endTime: itemForm.endTime,
    remark: itemForm.remark,
    cost: itemForm.cost,
    placeId: itemForm.placeId
  }
  try {
    if (itemForm.id) {
      const res = await updateItem(trip.value.id, itemForm.id, payload)
      const day = trip.value.days.find(d => d.id === itemForm.dayId)
      const item = day?.items.find(i => i.id === itemForm.id)
      if (item) Object.assign(item, res.data)
    } else {
      const res = await addItem(trip.value.id, payload)
      const day = trip.value.days.find(d => d.id === itemForm.dayId)
      day?.items.push(res.data)
    }
    itemDialog.value = false
    ElMessage.success('已保存')
  } catch (e) {
    ElMessage.error(e?.message || '保存失败')
  }
}

function onItemDialogClose() {
  releaseEditingLock()
  loadLocks()
}

async function removeItem(day, item) {
  try {
    await ElMessageBox.confirm(`确定删除「${item.name}」吗？`, '提示', { type: 'warning' })
  } catch (e) {
    return
  }
  try {
    await deleteItem(trip.value.id, item.id)
    day.items = day.items.filter(i => i.id !== item.id)
    ElMessage.success('已删除')
  } catch (e) {
    ElMessage.error(e?.message || '删除失败')
  }
}

async function onReorder(day) {
  try {
    await reorderItems(trip.value.id, { dayId: day.id, itemIds: day.items.map(i => i.id) })
    ElMessage.success('已保存排序')
  } catch (e) {
    ElMessage.error(e?.message || '排序保存失败')
  }
}

// ==================== 编辑锁 ====================

function slotOf(item) {
  const s = toHHmm(item.startTime) || '00:00'
  const e = toHHmm(item.endTime) || '23:59'
  return `${s}-${e}`
}

function lockOf(day, item) {
  const slot = slotOf(item)
  return locks.value.find(l => l.dayId === day.id && l.timeSlot === slot)
}

function lockOfOther(day, item) {
  const l = lockOf(day, item)
  if (l && l.userId !== userStore.user?.id) return l
  return null
}

function startHeartbeat(lockId) {
  if (editingLock?.timer) clearInterval(editingLock.timer)
  editingLock.timer = setInterval(async () => {
    try {
      await heartbeatLock(trip.value.id, lockId)
    } catch (e) {
      ElMessage.warning('编辑锁续期失败，请尽快保存')
    }
  }, 120000)
}

async function releaseEditingLock() {
  if (editingLock?.lockId && trip.value) {
    try {
      await releaseLock(trip.value.id, editingLock.lockId)
    } catch (e) {
      /* 忽略释放失败 */
    }
  }
  if (editingLock?.timer) {
    clearInterval(editingLock.timer)
    editingLock.timer = null
  }
  editingLock = null
}

async function loadLocks() {
  if (!trip.value) return
  try {
    const res = await listLocks(trip.value.id)
    locks.value = res.data || []
  } catch (e) {
    /* 静默 */
  }
}

// ==================== 版本 ====================

function openSaveVersion() {
  versionSummary.value = ''
  versionDialog.value = true
}

async function doSaveVersion() {
  try {
    await saveVersion(trip.value.id, { changeSummary: versionSummary.value })
    versionDialog.value = false
    ElMessage.success('版本已保存')
  } catch (e) {
    ElMessage.error(e?.message || '保存失败')
  }
}

function openVersionHistory() {
  diff.value = null
  versionDrawer.value = true
  loadVersions()
}

async function loadVersions() {
  try {
    const res = await listVersions(trip.value.id)
    versions.value = res.data || []
  } catch (e) {
    ElMessage.error(e?.message || '加载失败')
  }
}

async function showDiff(v) {
  if (diff.value && diff.value.toVersion === v.versionNo) {
    diff.value = null
    return
  }
  try {
    const res = await diffVersions(trip.value.id, v.versionNo - 1, v.versionNo)
    diff.value = res.data
  } catch (e) {
    ElMessage.error(e?.message || '对比失败')
  }
}

// ==================== 地点库 ====================

function openPlacePicker() {
  placeKeyword.value = ''
  placeList.value = []
  placeDialog.value = true
}

async function searchPlace() {
  try {
    const res = await searchPlaces({ name: placeKeyword.value, pageNum: 1, pageSize: 20 })
    placeList.value = res.data?.records || []
  } catch (e) {
    ElMessage.error(e?.message || '搜索失败')
  }
}

function pickPlace(p) {
  itemForm.name = p.name
  itemForm.placeId = p.id
  itemForm.itemType = p.placeType || 'other'
  if (p.avgCost != null) itemForm.cost = p.avgCost
  placeDialog.value = false
}

onMounted(() => {
  load()
  lockRefreshTimer = setInterval(loadLocks, 30000)
})

onUnmounted(() => {
  releaseEditingLock()
  if (lockRefreshTimer) clearInterval(lockRefreshTimer)
})
</script>

<style scoped>
.trip-edit {
  max-width: 760px;
  margin: 0 auto;
  padding: 16px;
}

.header {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 16px;
}

.header .title {
  flex: 1;
  min-width: 120px;
  font-size: 18px;
  margin: 0;
}

.days {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.day-card {
  border: 1px solid #e4e7ed;
  border-radius: 8px;
  padding: 12px;
}

.day-header {
  display: flex;
  align-items: center;
  gap: 8px;
}

.day-index {
  font-weight: 600;
  color: #409eff;
  flex-shrink: 0;
}

.day-title {
  flex: 1;
  font-weight: 500;
}

.day-actions {
  display: flex;
  gap: 6px;
}

.day-remark {
  margin-top: 4px;
  color: #909399;
  font-size: 13px;
}

.items {
  margin-top: 8px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.item-row {
  display: flex;
  align-items: center;
  gap: 8px;
  background: #f7f8fa;
  border-radius: 6px;
  padding: 8px;
}

.drag-handle {
  cursor: grab;
  color: #c0c4cc;
  user-select: none;
}

.item-info {
  flex: 1;
  min-width: 0;
}

.item-name {
  font-weight: 500;
}

.item-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 2px;
  color: #606266;
  font-size: 12px;
  flex-wrap: wrap;
}

.item-remark {
  color: #909399;
  font-size: 12px;
  margin-top: 2px;
}

.item-actions {
  display: flex;
  gap: 6px;
  flex-shrink: 0;
}

.add-item {
  margin-top: 8px;
  width: 100%;
}

.time-row {
  display: flex;
  justify-content: space-between;
  width: 100%;
}

.place-list {
  margin-top: 12px;
  max-height: 300px;
  overflow-y: auto;
}

.place-row {
  padding: 8px 4px;
  border-bottom: 1px solid #f0f0f0;
  cursor: pointer;
}

.place-row:hover {
  background: #f5f7fa;
}

.place-name {
  font-weight: 500;
}

.place-meta {
  color: #909399;
  font-size: 12px;
}

/* 版本历史 */
.empty-tip {
  color: #909399;
  text-align: center;
  padding: 24px 0;
}

.version-row {
  border-bottom: 1px solid #f0f0f0;
  padding: 12px 4px;
}

.version-head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.version-no {
  font-weight: 600;
  color: #409eff;
  flex-shrink: 0;
}

.version-summary {
  font-weight: 500;
}

.version-meta {
  color: #909399;
  font-size: 12px;
  margin-top: 2px;
}

.diff-btn {
  margin-top: 6px;
}

.diff-box {
  margin-top: 8px;
  background: #f7f8fa;
  border-radius: 6px;
  padding: 8px;
}

.diff-day {
  margin-bottom: 8px;
}

.diff-day-title {
  font-weight: 500;
  margin-bottom: 4px;
}

.diff-item {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  padding: 3px 0;
  font-size: 13px;
}

.diff-name {
  font-weight: 500;
}

.diff-status {
  font-size: 12px;
  padding: 0 6px;
  border-radius: 4px;
}

.diff-status.added { background: #f0f9eb; color: #67c23a; }
.diff-status.removed { background: #fef0f0; color: #f56c6c; }
.diff-status.modified { background: #fdf6ec; color: #e6a23c; }
.diff-status.unchanged { background: #f4f4f5; color: #909399; }

.diff-field {
  color: #606266;
  font-size: 12px;
}

@media (max-width: 768px) {
  .trip-edit {
    padding: 12px;
  }

  .header .title {
    font-size: 16px;
  }
}
</style>
