package com.ruoyi.userapi.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.userapi.config.ApiMemberContext;
import com.ruoyi.userapi.service.RecommendService;

/**
 * 智能推荐接口（四期 T30）。
 * /hot 游客可用（ApiWebConfig 白名单）；/mine 需会员登录态。
 *
 * @author 阿婆干饭社
 */
@RestController
@RequestMapping("/api/recommend")
public class ApiRecommendController
{
    /** 默认返回条数（首页横滑栏一屏） */
    private static final int DEFAULT_LIMIT = 8;

    /** 返回条数上限（防大分页拖库） */
    private static final int MAX_LIMIT = 20;

    @Autowired
    private RecommendService recommendService;

    /** 销量热度榜（游客可用，登录用户由前端改调 /mine） */
    @GetMapping("/hot")
    public AjaxResult hot(@RequestParam(defaultValue = "8") int limit)
    {
        return AjaxResult.success(recommendService.hotGoods(sanitize(limit)));
    }

    /** 个性化推荐（ItemCF + 热度兜底） */
    @GetMapping("/mine")
    public AjaxResult mine(@RequestParam(defaultValue = "8") int limit)
    {
        return AjaxResult.success(recommendService.recommendForMember(ApiMemberContext.requireMemberId(), sanitize(limit)));
    }

    private int sanitize(int limit)
    {
        return Math.min(Math.max(limit, 1), MAX_LIMIT);
    }
}
