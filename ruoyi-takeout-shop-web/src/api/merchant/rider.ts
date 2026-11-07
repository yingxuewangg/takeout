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
