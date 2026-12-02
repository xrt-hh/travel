import request from '../utils/request'

/**
 * 报名审批相关接口。request.js 已统一解包 Result。
 */

/** 报名：必填理由（50 字内）+ 选填补充。 */
export function applyRecruit(id, data) {
  return request.post(`/recruit/${id}/apply`, data)
}

/** 申请列表（团主视角）。 */
export function listApplications(id) {
  return request.get(`/recruit/${id}/applications`)
}

/** 审批通过。 */
export function approveApplication(id) {
  return request.post(`/application/${id}/approve`)
}

/** 审批拒绝（附理由）。 */
export function rejectApplication(id, reason) {
  return request.post(`/application/${id}/reject`, { reason })
}

/** 我的申请列表。 */
export function listMyApplications(params) {
  return request.get('/application/mine', { params })
}

/** 成员列表。 */
export function listMembers(id) {
  return request.get(`/recruit/${id}/members`)
}
