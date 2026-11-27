package com.ruoyi.merchant.controller;

import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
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
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.merchant.domain.BizRiderApply;
import com.ruoyi.merchant.service.RiderApplyService;

/**
 * 管理端骑手申请审核（T40）：小程序会员提交的「申请成为骑手」在此审核。
 * 权限沿用骑手管理的既有权限，无需新增菜单：
 * - 查看申请 = merchant:rider:list
 * - 审核通过（等价于绑定骑手）= merchant:rider:add
 * - 审核拒绝 = merchant:rider:edit
 *
 * @author 阿婆干饭社
 */
@RestController
@RequestMapping("/merchant/rider/apply")
public class RiderApplyController extends BaseController
{
    @Autowired
    private RiderApplyService riderApplyService;

    /**
     * 申请分页列表（status 为空查全部；keyword 模糊姓名/电话/会员ID）
     */
    @PreAuthorize("@ss.hasPermi('merchant:rider:list')")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam(required = false) Integer status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "10") long pageSize)
    {
        IPage<BizRiderApply> page = riderApplyService.listApplies(status, keyword, pageNum, pageSize);
        TableDataInfo rsp = new TableDataInfo(page.getRecords(), page.getTotal());
        rsp.setCode(200);
        rsp.setMsg("查询成功");
        return rsp;
    }

    /**
     * 审核通过：写入 biz_rider 完成绑定
     */
    @PreAuthorize("@ss.hasPermi('merchant:rider:add')")
    @Log(title = "骑手申请审核通过", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/approve")
    public AjaxResult approve(@PathVariable Long id)
    {
        riderApplyService.approve(id, SecurityUtils.getUsername());
        return success("审核通过，该会员已成为骑手");
    }

    /**
     * 审核拒绝：记录拒绝原因（可选）
     */
    @PreAuthorize("@ss.hasPermi('merchant:rider:edit')")
    @Log(title = "骑手申请审核拒绝", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body)
    {
        String remark = null;
        if (body != null && body.get("remark") != null)
        {
            remark = String.valueOf(body.get("remark"));
        }
        riderApplyService.reject(id, SecurityUtils.getUsername(), remark);
        return success("已拒绝该申请");
    }
}
