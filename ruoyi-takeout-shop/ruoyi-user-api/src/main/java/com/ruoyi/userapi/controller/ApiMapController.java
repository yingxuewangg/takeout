package com.ruoyi.userapi.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.utils.StringUtils;

/**
 * 腾讯地图配置接口（四期 T34）。
 *
 * GET /api/map/config：下发腾讯位置服务 key（key 只存服务端配置，不硬编码进前端仓库）。
 * 小程序端在进入地址选点页时获取 key，再调用腾讯地图选点插件/SDK。
 * 在白名单中放行（ApiWebConfig），无需登录态。
 *
 * @author 阿婆干饭社
 */
@RestController
@RequestMapping("/api/map")
public class ApiMapController extends BaseController
{
    /** 腾讯位置服务 key（takeout.qqmap.key，环境变量 TENCENT_MAP_KEY 注入） */
    @Value("${takeout.qqmap.key:}")
    private String qqMapKey;

    @GetMapping("/config")
    public AjaxResult config()
    {
        // 未配置 key 时返回空串而非抛异常：避免每次进选点页都刷一条 ERROR 日志；
        // 前端拿到空 key 会走"无 key 降级"（微信原生选点仍可用，仅不自动拆省市区）。
        AjaxResult ajax = AjaxResult.success();
        ajax.put("key", StringUtils.isEmpty(qqMapKey) ? "" : qqMapKey);
        ajax.put("configured", StringUtils.isNotEmpty(qqMapKey));
        return ajax;
    }
}
