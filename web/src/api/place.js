import request from '../utils/request'

/** 地点库搜索（名称/城市/类型 + 分页）。返回 data 为 MP 的 Page 对象。 */
export function searchPlaces(params) {
  return request.get('/place/search', { params })
}
