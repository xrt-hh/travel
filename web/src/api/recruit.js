import request from '../utils/request'

/**
 * 招募相关接口。request.js 已统一解包 Result，这里直接返回 res（含 code/message/data）。
 */

/** 招募列表：6 维度筛选 + 3 排序 + 搜索 + 分页。返回 data 为 MP 的 Page 对象。 */
export function listRecruits(params) {
  return request.get('/recruit/list', { params })
}

/** 招募详情（三段式）。返回 data 为 RecruitVO。 */
export function getRecruitDetail(id) {
  return request.get(`/recruit/${id}`)
}

/** 主题标签云（列表筛选维度来源）。返回 data 为 TagVO[]。 */
export function listTags() {
  return request.get('/tag/list')
}

/** 发布招募（普通/探索式）。返回 data 为 RecruitVO。 */
export function createRecruit(data) {
  return request.post('/recruit', data)
}

/** 收藏招募。登录态。 */
export function favoriteRecruit(id) {
  return request.post(`/recruit/${id}/favorite`)
}

/** 取消收藏。登录态。 */
export function unfavoriteRecruit(id) {
  return request.delete(`/recruit/${id}/favorite`)
}

/** 我的收藏列表。返回 data 为 MP 的 Page 对象。 */
export function listFavorites(params) {
  return request.get('/recruit/favorites', { params })
}

/** 我发布的招募列表（团主视角，含所有状态）。返回 data 为 MP 的 Page 对象。 */
export function listMine(params) {
  return request.get('/recruit/mine', { params })
}
