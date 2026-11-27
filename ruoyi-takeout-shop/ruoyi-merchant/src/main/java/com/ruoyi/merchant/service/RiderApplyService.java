package com.ruoyi.merchant.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.ruoyi.merchant.domain.BizRiderApply;

/**
 * 骑手申请（T40）：小程序会员提交申请，商家端审核绑定。
 *
 * @author 阿婆干饭社
 */
public interface RiderApplyService
{
    /** 待审核 */
    int STATUS_PENDING = 0;
    /** 已通过 */
    int STATUS_APPROVED = 1;
    /** 已拒绝 */
    int STATUS_REJECTED = 2;

    /**
     * 会员提交骑手申请：已是骑手直接拒绝；存在待审核申请则更新姓名/电话（幂等）。
     * @return 提交后的申请记录
     */
    BizRiderApply submit(Long memberId, String realName, String phone);

    /**
     * 查询会员最近一次申请（无则返回 null），供小程序展示审核状态
     */
    BizRiderApply myLatest(Long memberId);

    /**
     * 管理端分页：status 为空查全部（待审核优先）；keyword 模糊姓名/电话/会员ID
     */
    IPage<BizRiderApply> listApplies(Integer status, String keyword, long pageNum, long pageSize);

    /**
     * 审核通过：写入 biz_rider 完成绑定并回填 rider_id；已处理则幂等返回
     */
    void approve(Long id, String auditBy);

    /**
     * 审核拒绝：记录拒绝原因；已处理则幂等返回
     */
    void reject(Long id, String auditBy, String remark);

    /**
     * 管理员手动绑定骑手后，把该会员的待审核申请标记为通过（避免重复审核）
     */
    void markHandled(Long memberId, Long riderId);
}
