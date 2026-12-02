import request from '../utils/request'

/** 登录：手机号 + 密码。返回 data = { token, user }。 */
export function login(phone, password) {
  return request.post('/auth/login', { phone, password })
}
