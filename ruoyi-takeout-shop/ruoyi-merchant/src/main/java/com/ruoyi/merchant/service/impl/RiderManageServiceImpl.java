package com.ruoyi.merchant.service.impl;

import java.util.Date;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.merchant.domain.BizRider;
import com.ruoyi.merchant.mapper.BizRiderMapper;
import com.ruoyi.merchant.service.RiderApplyService;
import com.ruoyi.merchant.service.RiderManageService;

/**
 * 商家端骑手管理实现（四期 T36）。
 * biz_rider.member_id 唯一索引兜底 + 服务层前置校验，防同一会员重复绑定。
 *
 * @author 阿婆干饭社
 */
@Service
public class RiderManageServiceImpl implements RiderManageService
{
    @Autowired
    private BizRiderMapper riderMapper;

    @Autowired
    private RiderApplyService riderApplyService;

    @Override
    public IPage<BizRider> listRiders(String keyword, long pageNum, long pageSize)
    {
        LambdaQueryWrapper<BizRider> wrapper = new LambdaQueryWrapper<BizRider>()
                .orderByDesc(BizRider::getId);
        if (StringUtils.isNotEmpty(keyword))
        {
            wrapper.and(w -> w.like(BizRider::getRiderName, keyword)
                    .or().like(BizRider::getRiderPhone, keyword)
                    .or().apply("member_id like {0}", "%" + keyword + "%"));
        }
        return riderMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
    }

    @Override
    public void addRider(Long memberId, String riderName, String riderPhone)
    {
        if (memberId == null || memberId <= 0)
        {
            throw new ServiceException("请填写正确的会员ID（会员可在小程序「配送工作台」提交申请，审核通过后自动绑定）");
        }
        if (StringUtils.isEmpty(riderName))
        {
            throw new ServiceException("请填写骑手姓名");
        }
        Long existed = riderMapper.selectCount(new LambdaQueryWrapper<BizRider>()
                .eq(BizRider::getMemberId, memberId));
        if (existed != null && existed > 0)
        {
            throw new ServiceException("该会员ID已绑定为骑手，无需重复绑定");
        }
        Date now = DateUtils.getNowDate();
        BizRider rider = new BizRider();
        rider.setMemberId(memberId);
        rider.setRiderName(riderName.trim());
        rider.setRiderPhone(StringUtils.isNotEmpty(riderPhone) ? riderPhone.trim() : "");
        rider.setAccepting(1);
        rider.setCreateTime(now);
        rider.setUpdateTime(now);
        try
        {
            riderMapper.insert(rider);
        }
        catch (org.springframework.dao.DuplicateKeyException e)
        {
            // 并发重复绑定由唯一索引兜底
            throw new ServiceException("该会员ID已绑定为骑手，无需重复绑定");
        }
        // 若该会员有在小程序提交的待审核申请，同步标记为通过，避免重复审核
        riderApplyService.markHandled(memberId, rider.getId());
    }

    @Override
    public void updateRider(Long id, String riderName, String riderPhone, Integer accepting)
    {
        BizRider existed = riderMapper.selectById(id);
        if (existed == null)
        {
            throw new ServiceException("骑手不存在或已删除");
        }
        if (StringUtils.isEmpty(riderName))
        {
            throw new ServiceException("请填写骑手姓名");
        }
        if (accepting == null || (accepting != 0 && accepting != 1))
        {
            throw new ServiceException("接单开关取值非法（1接单中 0暂停）");
        }
        riderMapper.update(null, new LambdaUpdateWrapper<BizRider>()
                .eq(BizRider::getId, id)
                .set(BizRider::getRiderName, riderName.trim())
                .set(BizRider::getRiderPhone, StringUtils.isNotEmpty(riderPhone) ? riderPhone.trim() : "")
                .set(BizRider::getAccepting, accepting)
                .set(BizRider::getUpdateTime, DateUtils.getNowDate()));
    }

    @Override
    public void removeRider(Long id)
    {
        BizRider existed = riderMapper.selectById(id);
        if (existed == null)
        {
            throw new ServiceException("骑手不存在或已删除");
        }
        // 历史订单 biz_order.rider_id / biz_order_delivery 记录保留，仅解除登录分流身份
        riderMapper.deleteById(id);
    }
}
