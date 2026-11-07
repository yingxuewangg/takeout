package com.ruoyi.merchant.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.ruoyi.merchant.domain.BizRider;

/**
 * 商家端骑手管理（四期 T36）：绑定会员为骑手 / 编辑信息 / 启停接单 / 解绑删除。
 *
 * @author 阿婆干饭社
 */
public interface RiderManageService
{
    /**
     * 骑手分页列表（keyword 模糊匹配姓名/电话/会员ID）
     */
    IPage<BizRider> listRiders(String keyword, long pageNum, long pageSize);

    /**
     * 新增绑定：memberId 未被绑定为骑手（唯一）。
     * 注意：不校验 biz_member 存在性——biz_member 属 userapi 模块专属表，merchant 不反向引用
     * （与留言管理「会员昵称」同口径）；填错 memberId 的表现为该骑手无法登录使用，删除重绑即可。
     */
    void addRider(Long memberId, String riderName, String riderPhone);

    /**
     * 编辑骑手：姓名/电话/接单开关
     */
    void updateRider(Long id, String riderName, String riderPhone, Integer accepting);

    /**
     * 解绑删除骑手档案（订单上的历史 rider_id 保留，不影响已完成配送记录）
     */
    void removeRider(Long id);
}
