import request from './request'

/** 登录：返回 { token, userId, nickname, role, shopId } */
export const login = (payload) => request.post('/auth/login', payload)

/** 注册：role 只能是 USER / MERCHANT */
export const register = (payload) => request.post('/auth/register', payload)

/** 登出：服务端令牌版本自增，旧 token 立即失效 */
export const logout = () => request.post('/auth/logout')

/** 当前登录用户资料（含商家店铺审核状态） */
export const me = () => request.get('/auth/me')
