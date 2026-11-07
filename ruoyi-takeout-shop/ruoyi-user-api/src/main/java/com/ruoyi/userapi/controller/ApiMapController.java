package com.ruoyi.userapi.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.common.exception.ServiceException;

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
        if (StringUtils.isEmpty(qqMapKey))
        {
            throw new ServiceException("地图服务未配置（takeout.qqmap.key / TENCENT_MAP_KEY）");
        }
        AjaxResult ajax = AjaxResult.success();
        ajax.put("key", qqMapKey);
        return ajax;
    }
}
