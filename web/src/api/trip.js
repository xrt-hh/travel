import request from '../utils/request'

/**
 * 行程共建相关接口。request.js 已统一解包 Result。
 */

/** 行程详情。 */
export function getTripDetail(id) {
  return request.get(`/trip/${id}`)
}

/** 按招募查行程（供招募详情页跳转）。 */
export function getTripByRecruit(recruitId) {
  return request.get(`/trip/by-recruit/${recruitId}`)
}

/** 新增一天。 */
export function addDay(tripId, data) {
  return request.post(`/trip/${tripId}/day`, data)
}

/** 修改某天。 */
export function updateDay(tripId, dayId, data) {
  return request.put(`/trip/${tripId}/day/${dayId}`, data)
}

/** 删除某天（至少保留 1 天）。 */
export function deleteDay(tripId, dayId) {
  return request.delete(`/trip/${tripId}/day/${dayId}`)
}

/** 新增地点项。 */
export function addItem(tripId, data) {
  return request.post(`/trip/${tripId}/item`, data)
}

/** 修改地点项。 */
export function updateItem(tripId, itemId, data) {
  return request.put(`/trip/${tripId}/item/${itemId}`, data)
}

/** 删除地点项。 */
export function deleteItem(tripId, itemId) {
  return request.delete(`/trip/${tripId}/item/${itemId}`)
}

/** 地点项排序。 */
export function reorderItems(tripId, data) {
  return request.post(`/trip/${tripId}/items/reorder`, data)
}

// ==================== 版本（模块 B） ====================

/** 保存当前行程为新版本。 */
export function saveVersion(tripId, data) {
  return request.post(`/trip/${tripId}/version`, data)
}

/** 版本历史列表。 */
export function listVersions(tripId) {
  return request.get(`/trip/${tripId}/versions`)
}

/** 两版本并排 diff。 */
export function diffVersions(tripId, fromVersion, toVersion) {
  return request.get(`/trip/${tripId}/versions/${fromVersion}/diff`, { params: { target: toVersion } })
}

// ==================== 编辑锁（模块 C） ====================

/** 获取编辑锁。 */
export function acquireLock(tripId, data) {
  return request.post(`/trip/${tripId}/lock`, data)
}

/** 心跳续期。 */
export function heartbeatLock(tripId, lockId) {
  return request.put(`/trip/${tripId}/lock/${lockId}`)
}

/** 释放锁。 */
export function releaseLock(tripId, lockId) {
  return request.delete(`/trip/${tripId}/lock/${lockId}`)
}

/** 查询某天各时段占用（dayId 可空，查全部天）。 */
export function listLocks(tripId, dayId) {
  return request.get(`/trip/${tripId}/locks`, { params: { dayId } })
}
