import request from '@/utils/request'
import type { AjaxResult, TableDataInfo } from '@/types'

/** 骑手档案（四期 T36） */
export interface RiderRow {
  id: number
  /** 绑定会员ID（小程序登录会员，唯一） */
  memberId: number
  riderName: string
  riderPhone: string
  /** 接单开关（1接单中 0已暂停） */
  accepting: number
  createTime: string
  updateTime: string
}

export interface RiderQueryParams {
  keyword?: string
  pageNum: number
  pageSize: number
}

/** 查询骑手分页列表（keyword 模糊匹配姓名/电话/会员ID） */
export function listRider(query: RiderQueryParams): Promise<TableDataInfo<RiderRow[]>> {
  return request({
    url: '/merchant/rider/list',
    method: 'get',
    params: query
  })
}

/** 新增绑定骑手（会员ID + 姓名 + 电话） */
export function addRider(data: { memberId: number; riderName: string; riderPhone?: string }): Promise<AjaxResult> {
  return request({
    url: '/merchant/rider',
    method: 'post',
    data
  })
}

/** 编辑骑手（姓名/电话/接单开关） */
export function updateRider(id: number, data: { riderName: string; riderPhone?: string; accepting: number }): Promise<AjaxResult> {
  return request({
    url: '/merchant/rider/' + id,
    method: 'put',
    data
  })
}

/** 删除（解绑）骑手 */
export function delRider(id: number): Promise<AjaxResult> {
  return request({
    url: '/merchant/rider/' + id,
    method: 'delete'
  })
}
/** 骑手申请（T40） */
export interface RiderApplyRow {
  id: number
  /** 申请会员ID */
  memberId: number
  /** 申请人姓名 */
  realName: string
  /** 申请人电话 */
  phone: string
  /** 审核状态：0待审核 1已通过 2已拒绝 */
  status: number
  /** 审核备注/拒绝原因 */
  auditRemark?: string
  /** 通过后生成的骑手ID */
  riderId?: number
  /** 审核人 */
  auditBy?: string
  /** 审核时间 */
  auditTime?: string
  /** 提交时间 */
  createTime: string
}

export interface RiderApplyQueryParams {
  status?: number
  keyword?: string
  pageNum: number
  pageSize: number
}

/** 骑手申请分页列表（status 为空查全部；keyword 模糊姓名/电话/会员ID） */
export function listRiderApply(query: RiderApplyQueryParams): Promise<TableDataInfo<RiderApplyRow[]>> {
  return request({
    url: '/merchant/rider/apply/list',
    method: 'get',
    params: query
  })
}

/** 审核通过（写入骑手绑定） */
export function approveRiderApply(id: number): Promise<AjaxResult> {
  return request({
    url: '/merchant/rider/apply/' + id + '/approve',
    method: 'put'
  })
}

/** 审核拒绝（可填拒绝原因） */
export function rejectRiderApply(id: number, remark?: string): Promise<AjaxResult> {
  return request({
    url: '/merchant/rider/apply/' + id + '/reject',
    method: 'put',
    data: { remark }
  })
}
