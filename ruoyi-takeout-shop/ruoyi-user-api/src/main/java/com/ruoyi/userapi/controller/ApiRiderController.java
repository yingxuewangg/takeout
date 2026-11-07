package com.ruoyi.userapi.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.merchant.domain.BizRider;
import com.ruoyi.userapi.config.ApiMemberContext;
import com.ruoyi.userapi.domain.vo.RiderOrderVo;
import com.ruoyi.userapi.domain.vo.RiderPoolVo;
import com.ruoyi.userapi.service.ApiRiderService;

/**
 * 小程序骑手接口（四期 T36/T38）：全部需要会员登录态（不在 ApiWebConfig 白名单）。
 * 骑手身份 = 登录会员 member_id 命中 biz_rider（商家端绑定），非骑手访问业务接口统一报
 * 「您还不是骑手」；前端工作台先调 /profile 分流。
 *
 * @author 阿婆干饭社
 */
@RestController
@RequestMapping("/api/rider")
public class ApiRiderController
{
    @Autowired
    private ApiRiderService apiRiderService;

    /**
     * 骑手身份判定（工作台分流依据）：isRider=false 时前端展示非骑手提示
     */
    @GetMapping("/profile")
    public AjaxResult profile()
    {
        Long memberId = ApiMemberContext.requireMemberId();
        BizRider rider = apiRiderService.profile(memberId);
        Map<String, Object> data = new HashMap<>();
        data.put("isRider", rider != null);
        data.put("rider", rider);
        return AjaxResult.success(data);
    }

    /**
     * 抢单大厅：已出餐待取餐 + 外卖 + 未分配骑手（含菜品摘要/地址/距离）
     */
    @GetMapping("/pool")
    public AjaxResult pool()
    {
        ApiMemberContext.requireMemberId();
        List<RiderPoolVo> pool = apiRiderService.pool();
        return AjaxResult.success(pool);
    }

    /**
     * 抢单（条件更新防并发重复抢）
     */
    @PostMapping("/orders/{id}/grab")
    public AjaxResult grab(@PathVariable Long id)
    {
        Long memberId = ApiMemberContext.requireMemberId();
        apiRiderService.grab(id, memberId);
        return AjaxResult.success("抢单成功");
    }

    /**
     * 骑手确认取餐（3 -> 4，仅本人订单）
     */
    @PostMapping("/orders/{id}/pickup")
    public AjaxResult pickup(@PathVariable Long id)
    {
        Long memberId = ApiMemberContext.requireMemberId();
        apiRiderService.pickup(id, memberId);
        return AjaxResult.success("取餐成功");
    }

    /**
     * 骑手确认送达（4 -> 5，仅本人订单）
     */
    @PostMapping("/orders/{id}/deliver")
    public AjaxResult deliver(@PathVariable Long id)
    {
        Long memberId = ApiMemberContext.requireMemberId();
        apiRiderService.deliver(id, memberId);
        return AjaxResult.success("送达成功");
    }

    /**
     * 我的配送单（scope=ongoing 进行中 / history 历史）
     */
    @GetMapping("/orders")
    public AjaxResult myOrders(@RequestParam(defaultValue = "ongoing") String scope)
    {
        Long memberId = ApiMemberContext.requireMemberId();
        List<RiderOrderVo> orders = apiRiderService.myOrders(memberId, scope);
        return AjaxResult.success(orders);
    }

    /**
     * 骑手位置上报（四期 T37）：骑手端页面存活期间 10-15 秒一次，仅本人配送中订单；
     * Redis 实时坐标（TTL 90 秒）+ 60 秒节流落库，重复上报幂等（覆盖式）
     */
    @PostMapping("/location")
    public AjaxResult reportLocation(@RequestBody ApiRiderService.LocationBody body)
    {
        Long memberId = ApiMemberContext.requireMemberId();
        apiRiderService.reportLocation(memberId, body.getOrderId(), body.getLongitude(), body.getLatitude());
        return AjaxResult.success();
    }
}
