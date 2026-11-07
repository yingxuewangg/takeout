package com.ruoyi.merchant.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.merchant.domain.BizRider;
import com.ruoyi.merchant.service.RiderManageService;

/**
 * 管理端骑手管理（四期 T36）：列表 / 新增绑定（会员ID+姓名+电话） / 编辑（含启停接单） / 删除。
 *
 * @author 阿婆干饭社
 */
@RestController
@RequestMapping("/merchant/rider")
public class RiderManageController extends BaseController
{
    @Autowired
    private RiderManageService riderManageService;

    /**
     * 骑手分页列表（keyword 模糊匹配姓名/电话/会员ID）
     */
    @PreAuthorize("@ss.hasPermi('merchant:rider:list')")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "10") long pageSize)
    {
        IPage<BizRider> page = riderManageService.listRiders(keyword, pageNum, pageSize);
        TableDataInfo rsp = new TableDataInfo(page.getRecords(), page.getTotal());
        rsp.setCode(200);
        rsp.setMsg("查询成功");
        return rsp;
    }

    /**
     * 新增绑定骑手（会员ID + 姓名 + 电话）
     */
    @PreAuthorize("@ss.hasPermi('merchant:rider:add')")
    @Log(title = "骑手绑定", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody BizRider rider)
    {
        riderManageService.addRider(rider.getMemberId(), rider.getRiderName(), rider.getRiderPhone());
        return success();
    }

    /**
     * 编辑骑手（姓名/电话/接单开关；路径参数 id 为准）
     */
    @PreAuthorize("@ss.hasPermi('merchant:rider:edit')")
    @Log(title = "骑手编辑", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public AjaxResult edit(@PathVariable Long id, @RequestBody BizRider rider)
    {
        riderManageService.updateRider(id, rider.getRiderName(), rider.getRiderPhone(), rider.getAccepting());
        return success();
    }

    /**
     * 删除（解绑）骑手
     */
    @PreAuthorize("@ss.hasPermi('merchant:rider:remove')")
    @Log(title = "骑手删除", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        riderManageService.removeRider(id);
        return success();
    }
}
