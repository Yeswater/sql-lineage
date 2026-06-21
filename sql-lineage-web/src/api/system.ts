import axios from 'axios'
import api from './request'

/** MyBatis Plus 分页结构 */
export interface PageResult<T> {
  records: T[]
  total: number
  size: number
  current: number
}

/** 系统用户 */
export interface SysUser {
  id?: number
  deptId?: number
  username: string
  nickName?: string
  password?: string
  email?: string
  phone?: string
  avatar?: string
  status?: string
  remark?: string
  createdAt?: string
  updatedAt?: string
  roleIds?: number[]
  postIds?: number[]
  deptName?: string
}

/** 用户详情（含 RBAC 关联） */
export interface SysUserDetail {
  user: SysUser
  deptId?: number
  deptName?: string
  roleIds: number[]
  postIds: number[]
}

/** 用户保存请求 */
export interface SysUserSavePayload {
  deptId?: number
  username: string
  nickName?: string
  password?: string
  email?: string
  phone?: string
  avatar?: string
  status?: string
  remark?: string
  roleIds?: number[]
  postIds?: number[]
}

/** 系统角色 */
export interface SysRole {
  id?: number
  roleName: string
  roleKey: string
  orderNum?: number
  dataScope?: string
  menuCheckStrictly?: boolean
  status?: string
  remark?: string
}

/** 角色详情（含菜单与数据权限部门） */
export interface SysRoleDetail {
  role: SysRole
  menuIds: number[]
  deptIds: number[]
}

/** 角色菜单授权请求 */
export interface SysRoleMenuAssignPayload {
  menuIds: number[]
  menuCheckStrictly?: boolean
}

/** 角色数据权限请求 */
export interface SysRoleDataScopePayload {
  dataScope: string
  deptIds?: number[]
}

/** 系统菜单 */
export interface SysMenu {
  id?: number
  parentId?: number
  menuName: string
  orderNum?: number
  path?: string
  component?: string
  menuType?: string
  visible?: boolean
  status?: string
  perms?: string
  icon?: string
  isFrame?: boolean
  isCache?: boolean
  children?: SysMenu[]
}

/** 系统部门 */
export interface SysDept {
  id?: number
  parentId?: number
  deptName: string
  orderNum?: number
  leader?: string
  phone?: string
  email?: string
  status?: string
  children?: SysDept[]
}

/** 系统岗位 */
export interface SysPost {
  id?: number
  postCode: string
  postName: string
  orderNum?: number
  status?: string
  remark?: string
}

/** 字典类型 */
export interface SysDictType {
  id?: number
  dictName: string
  dictType: string
  status?: string
  remark?: string
}

/** 字典数据 */
export interface SysDictData {
  id?: number
  dictType: string
  dictLabel: string
  dictValue: string
  orderNum?: number
  status?: string
  remark?: string
}

// ─── IAM CRUD ───────────────────────────────────────────────

export function pageUsers(pageNum = 1, pageSize = 10, keyword = '') {
  return api.get<PageResult<SysUser>>('/system/user', { params: { pageNum, pageSize, keyword } })
}

export function getUser(id: number) {
  return api.get<SysUser>(`/system/user/${id}`)
}

export function getUserDetail(id: number) {
  return api.get<SysUserDetail>(`/system/user/${id}/detail`)
}

export function createUser(data: SysUserSavePayload) {
  return api.post<SysUser>('/system/user', data)
}

export function updateUser(id: number, data: SysUserSavePayload) {
  return api.put<SysUser>(`/system/user/${id}`, data)
}

export function resetUserPassword(id: number, password: string) {
  return api.put<void>(`/system/user/${id}/reset-password`, { password })
}

export function deleteUser(id: number) {
  return api.delete<void>(`/system/user/${id}`)
}

export function pageRoles(pageNum = 1, pageSize = 10, keyword = '') {
  return api.get<PageResult<SysRole>>('/system/role', { params: { pageNum, pageSize, keyword } })
}

export function listAllRoles() {
  return api.get<SysRole[]>('/system/role/all')
}

export function createRole(data: SysRole) {
  return api.post<SysRole>('/system/role', data)
}

export function updateRole(id: number, data: SysRole) {
  return api.put<SysRole>(`/system/role/${id}`, data)
}

export function deleteRole(id: number) {
  return api.delete<void>(`/system/role/${id}`)
}

export function getRoleDetail(id: number) {
  return api.get<SysRoleDetail>(`/system/role/${id}/detail`)
}

export function assignRoleMenus(id: number, data: SysRoleMenuAssignPayload) {
  return api.put<void>(`/system/role/${id}/menus`, data)
}

export function assignRoleDataScope(id: number, data: SysRoleDataScopePayload) {
  return api.put<void>(`/system/role/${id}/data-scope`, data)
}

export function pageMenus(pageNum = 1, pageSize = 10, menuName = '', status = '', menuType = '') {
  return api.get<PageResult<SysMenu>>('/system/menu', {
    params: {
      pageNum,
      pageSize,
      menuName: menuName || undefined,
      status: status || undefined,
      menuType: menuType || undefined
    }
  })
}

/** 完整菜单树（上级菜单选择器等） */
export function listMenuTree() {
  return api.get<SysMenu[]>('/system/menu/tree')
}

export function createMenu(data: SysMenu) {
  return api.post<SysMenu>('/system/menu', data)
}

export function updateMenu(id: number, data: Partial<SysMenu>) {
  return api.put<SysMenu>(`/system/menu/${id}`, data)
}

export function deleteMenu(id: number) {
  return api.delete<void>(`/system/menu/${id}`)
}

export function listDepts() {
  return api.get<SysDept[]>('/system/dept')
}

export function createDept(data: SysDept) {
  return api.post<SysDept>('/system/dept', data)
}

export function updateDept(id: number, data: SysDept) {
  return api.put<SysDept>(`/system/dept/${id}`, data)
}

export function deleteDept(id: number) {
  return api.delete<void>(`/system/dept/${id}`)
}

export function pagePosts(pageNum = 1, pageSize = 10, keyword = '') {
  return api.get<PageResult<SysPost>>('/system/post', { params: { pageNum, pageSize, keyword } })
}

export function listAllPosts() {
  return api.get<SysPost[]>('/system/post/all')
}

export function createPost(data: SysPost) {
  return api.post<SysPost>('/system/post', data)
}

export function updatePost(id: number, data: SysPost) {
  return api.put<SysPost>(`/system/post/${id}`, data)
}

export function deletePost(id: number) {
  return api.delete<void>(`/system/post/${id}`)
}

export function pageDictTypes(pageNum = 1, pageSize = 10, keyword = '') {
  return api.get<PageResult<SysDictType>>('/system/dict/type', { params: { pageNum, pageSize, keyword } })
}

export function listDictData(dictType: string) {
  return api.get<SysDictData[]>(`/system/dict/data/${dictType}`)
}

export function createDictType(data: SysDictType) {
  return api.post<SysDictType>('/system/dict/type', data)
}

export function updateDictType(id: number, data: SysDictType) {
  return api.put<SysDictType>(`/system/dict/type/${id}`, data)
}

export function deleteDictType(id: number) {
  return api.delete<void>(`/system/dict/type/${id}`)
}

export function createDictData(data: SysDictData) {
  return api.post<SysDictData>('/system/dict/data', data)
}

export function updateDictData(id: number, data: SysDictData) {
  return api.put<SysDictData>(`/system/dict/data/${id}`, data)
}

export function deleteDictData(id: number) {
  return api.delete<void>(`/system/dict/data/${id}`)
}

// ─── 运维中心（原有） ───────────────────────────────────────

interface TaskListParams {
  page?: number
  size?: number
}

/** 获取所有线程池状态 */
export function getThreadPoolStatus() {
  return api.get('/system/thread-pools')
}

/** 动态调整线程池并发量 */
export function updateThreadPool(poolName: string, corePoolSize: number, maxPoolSize: number) {
  return api.put(`/system/thread-pools/${poolName}`, { corePoolSize, maxPoolSize })
}

/** 分页查询批处理任务 */
export function getRecentTasks(params: TaskListParams = {}) {
  return api.get('/system/tasks/recent', { params: { page: params.page || 1, size: params.size || 20 } })
}

/** 查询任务详情 */
export function getTaskDetail(taskId: string) {
  return api.get(`/system/tasks/${taskId}`)
}

/** 分页查询错误日志 */
export function listErrorLogs(page = 1, size = 20, retryStatus = '') {
  const params: Record<string, string | number> = { page, size }
  if (retryStatus) params.retryStatus = retryStatus
  return api.get('/system/error-logs', { params })
}

/** 重试单个错误日志 */
export function retryErrorLog(id: number | string) {
  return api.post(`/system/error-logs/${id}/retry`)
}

/** 重试任务中所有错误 */
export function retryTaskErrors(taskId: string) {
  return api.post(`/system/tasks/${taskId}/retry-all`)
}

/** 查询流程节点 */
export function getFlowNodes(params: Record<string, unknown>) {
  return api.get('/system/flow-nodes', { params })
}

/** 获取 SQLGlot Sidecar 连接状态 */
export function getSidecarStatus() {
  return api.get('/system/parser/sidecar-status')
}

/** 获取 Actuator 健康状态（不走 /api/v1 前缀） */
export function getSystemHealth() {
  return axios.get('/actuator/health').then(res => res.data)
}

export default api
