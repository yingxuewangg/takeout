package com.ruoyi.userapi.service;

import java.util.List;
import com.ruoyi.merchant.domain.BizRider;
import com.ruoyi.userapi.domain.vo.RiderOrderVo;
import com.ruoyi.userapi.domain.vo.RiderPoolVo;

/**
 * 小程序骑手服务（四期 T36）：骑手身份判定 / 抢单大厅 / 抢单 / 取餐 / 送达 / 我的配送单。
 * 状态流转与商家端同一语义：条件更新（where 前置状态 + refund_status=0 + 本人骑手约束）
 * + 影响行数校验幂等；取餐/送达成功后发 order-status-changed 事件。
 *
 * @author 阿婆干饭社
 */
public interface ApiRiderService
{
    /**
     * 骑手身份判定（登录会员 → 骑手档案；返回 null 表示非骑手，前端据此分流工作台）
     */
    BizRider profile(Long memberId);

    /**
     * 抢单大厅：已出餐待取餐（status=3）+ 外卖（delivery_type=2）+ 无退款 + 未分配骑手，
     * 按下单时间升序最多 20 条，附菜品摘要与店铺->收货地址直线距离
     */
    List<RiderPoolVo> pool();

    /**
     * 抢单（条件更新防并发重复抢：两人同时抢同一单仅一人成功）；
     * 抢单不改变主状态（仍为 3，商家端出餐后即待取餐），仅写 biz_order.rider_id + 配送单
     */
    void grab(Long orderId, Long memberId);

    /**
     * 骑手确认取餐：3 -> 4（写 picked_up_time，与商家端「骑手已取餐」按钮互斥幂等）
     */
    void pickup(Long orderId, Long memberId);

    /**
     * 骑手确认送达：4 -> 5（写 delivered_time）
     */
    void deliver(Long orderId, Long memberId);

    /**
     * 我的配送单：scope=ongoing 进行中（状态 3/4）、history 历史（5/6），各限 50 条
     */
    List<RiderOrderVo> myOrders(Long memberId, String scope);
}
