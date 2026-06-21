import api from './request'

/** 登录请求 */
export interface LoginRequest {
  username: string
  password: string
}

/** 登录响应 */
export interface LoginResponse {
  token: string
}

/** 当前用户信息 */
export interface UserInfo {
  userId: number
  deptId?: number
  username: string
  nickName?: string
  avatar?: string
  roles?: string[]
  permissions?: string[]
}

/** 路由元信息 */
export interface MenuMeta {
  title?: string
  icon?: string
  noCache?: boolean
  link?: string
}

/** 动态路由菜单节点 */
export interface MenuRouter {
  id?: number
  parentId?: number
  name?: string
  path: string
  hidden?: boolean
  redirect?: string
  component?: string
  /** 菜单类型：M 目录 / C 菜单 */
  menuType?: string
  alwaysShow?: boolean
  meta?: MenuMeta
  children?: MenuRouter[]
}

/** 用户登录 */
export function login(data: LoginRequest) {
  return api.post<LoginResponse>('/auth/login', data)
}

/** 获取当前用户信息 */
export function getInfo() {
  return api.get<UserInfo>('/auth/getInfo')
}

/** 获取当前用户路由菜单 */
export function getRouters() {
  return api.get<MenuRouter[]>('/auth/getRouters')
}
