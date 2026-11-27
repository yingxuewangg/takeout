package com.ruoyi.merchant.service.impl;

import java.util.Date;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.merchant.domain.BizRider;
import com.ruoyi.merchant.domain.BizRiderApply;
import com.ruoyi.merchant.mapper.BizRiderApplyMapper;
import com.ruoyi.merchant.mapper.BizRiderMapper;
import com.ruoyi.merchant.service.RiderApplyService;

/**
 * 骑手申请实现（T40）。
 * 审核通过时写入 biz_rider（member_id 唯一索引兜底重复绑定），并把 rider_id 回填到申请记录。
 *
 * @author 阿婆干饭社
 */
@Service
public class RiderApplyServiceImpl implements RiderApplyService
{
    @Autowired
    private BizRiderApplyMapper applyMapper;

    @Autowired
    private BizRiderMapper riderMapper;

    @Override
    public BizRiderApply submit(Long memberId, String realName, String phone)
    {
        if (memberId == null || memberId <= 0)
        {
            throw new ServiceException("登录状态异常，请重新登录后再申请");
        }
        if (StringUtils.isEmpty(realName))
        {
            throw new ServiceException("请填写真实姓名");
        }
        String name = realName.trim();
        String tel = StringUtils.isNotEmpty(phone) ? phone.trim() : "";

        // 已是骑手：无需申请
        Long riderCount = riderMapper.selectCount(new LambdaQueryWrapper<BizRider>()
                .eq(BizRider::getMemberId, memberId));
        if (riderCount != null && riderCount > 0)
        {
            throw new ServiceException("您已是骑手，无需重复申请");
        }

        Date now = DateUtils.getNowDate();
        // 已有待审核申请：更新姓名/电话（幂等）
        BizRiderApply pending = applyMapper.selectOne(new LambdaQueryWrapper<BizRiderApply>()
                .eq(BizRiderApply::getMemberId, memberId)
                .eq(BizRiderApply::getStatus, STATUS_PENDING)
                .orderByDesc(BizRiderApply::getId)
                .last("limit 1"));
        if (pending != null)
        {
            applyMapper.update(null, new LambdaUpdateWrapper<BizRiderApply>()
                    .eq(BizRiderApply::getId, pending.getId())
                    .set(BizRiderApply::getRealName, name)
                    .set(BizRiderApply::getPhone, tel)
                    .set(BizRiderApply::getUpdateTime, now));
            pending.setRealName(name);
            pending.setPhone(tel);
            return pending;
        }

        BizRiderApply apply = new BizRiderApply();
        apply.setMemberId(memberId);
        apply.setRealName(name);
        apply.setPhone(tel);
        apply.setStatus(STATUS_PENDING);
        apply.setAuditRemark("");
        apply.setCreateTime(now);
        apply.setUpdateTime(now);
        applyMapper.insert(apply);
        return apply;
    }

    @Override
    public BizRiderApply myLatest(Long memberId)
    {
        if (memberId == null)
        {
            return null;
        }
        return applyMapper.selectOne(new LambdaQueryWrapper<BizRiderApply>()
                .eq(BizRiderApply::getMemberId, memberId)
                .orderByDesc(BizRiderApply::getId)
                .last("limit 1"));
    }

    @Override
    public IPage<BizRiderApply> listApplies(Integer status, String keyword, long pageNum, long pageSize)
    {
        LambdaQueryWrapper<BizRiderApply> wrapper = new LambdaQueryWrapper<>();
        if (status != null)
        {
            wrapper.eq(BizRiderApply::getStatus, status);
        }
        if (StringUtils.isNotEmpty(keyword))
        {
            wrapper.and(w -> w.like(BizRiderApply::getRealName, keyword)
                    .or().like(BizRiderApply::getPhone, keyword)
                    .or().apply("member_id like {0}", "%" + keyword + "%"));
        }
        // 待审核(0) 优先，其次已通过(1)/已拒绝(2)；同一状态内按提交时间倒序
        wrapper.orderByAsc(BizRiderApply::getStatus).orderByDesc(BizRiderApply::getId);
        return applyMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
    }

    @Override
    @Transactional
    public void approve(Long id, String auditBy)
    {
        BizRiderApply apply = applyMapper.selectById(id);
        if (apply == null)
        {
            throw new ServiceException("申请不存在或已删除");
        }
        if (apply.getStatus() == null || apply.getStatus() != STATUS_PENDING)
        {
            // 已处理：幂等返回，避免重复点击报错
            return;
        }
        Date now = DateUtils.getNowDate();
        BizRider rider = riderMapper.selectOne(new LambdaQueryWrapper<BizRider>()
                .eq(BizRider::getMemberId, apply.getMemberId())
                .last("limit 1"));
        Long riderId;
        if (rider == null)
        {
            BizRider nr = new BizRider();
            nr.setMemberId(apply.getMemberId());
            nr.setRiderName(apply.getRealName());
            nr.setRiderPhone(StringUtils.isNotEmpty(apply.getPhone()) ? apply.getPhone() : "");
            nr.setAccepting(1);
            nr.setCreateTime(now);
            nr.setUpdateTime(now);
            try
            {
                riderMapper.insert(nr);
                riderId = nr.getId();
            }
            catch (DuplicateKeyException e)
            {
                // 并发/重复绑定：唯一索引兜底，取已存在的骑手
                BizRider existed = riderMapper.selectOne(new LambdaQueryWrapper<BizRider>()
                        .eq(BizRider::getMemberId, apply.getMemberId())
                        .last("limit 1"));
                riderId = existed != null ? existed.getId() : null;
            }
        }
        else
        {
            riderId = rider.getId();
        }

        applyMapper.update(null, new LambdaUpdateWrapper<BizRiderApply>()
                .eq(BizRiderApply::getId, id)
                .eq(BizRiderApply::getStatus, STATUS_PENDING)
                .set(BizRiderApply::getStatus, STATUS_APPROVED)
                .set(BizRiderApply::getRiderId, riderId)
                .set(BizRiderApply::getAuditBy, StringUtils.isNotEmpty(auditBy) ? auditBy : "")
                .set(BizRiderApply::getAuditTime, now)
                .set(BizRiderApply::getAuditRemark, "审核通过")
                .set(BizRiderApply::getUpdateTime, now));
    }

    @Override
    public void reject(Long id, String auditBy, String remark)
    {
        BizRiderApply apply = applyMapper.selectById(id);
        if (apply == null)
        {
            throw new ServiceException("申请不存在或已删除");
        }
        if (apply.getStatus() == null || apply.getStatus() != STATUS_PENDING)
        {
            return;
        }
        Date now = DateUtils.getNowDate();
        applyMapper.update(null, new LambdaUpdateWrapper<BizRiderApply>()
                .eq(BizRiderApply::getId, id)
                .eq(BizRiderApply::getStatus, STATUS_PENDING)
                .set(BizRiderApply::getStatus, STATUS_REJECTED)
                .set(BizRiderApply::getAuditBy, StringUtils.isNotEmpty(auditBy) ? auditBy : "")
                .set(BizRiderApply::getAuditTime, now)
                .set(BizRiderApply::getAuditRemark, StringUtils.isNotEmpty(remark) ? remark.trim() : "")
                .set(BizRiderApply::getUpdateTime, now));
    }

    @Override
    public void markHandled(Long memberId, Long riderId)
    {
        if (memberId == null)
        {
            return;
        }
        Date now = DateUtils.getNowDate();
        applyMapper.update(null, new LambdaUpdateWrapper<BizRiderApply>()
                .eq(BizRiderApply::getMemberId, memberId)
                .eq(BizRiderApply::getStatus, STATUS_PENDING)
                .set(BizRiderApply::getStatus, STATUS_APPROVED)
                .set(BizRiderApply::getRiderId, riderId)
                .set(BizRiderApply::getAuditRemark, "管理员手动绑定")
                .set(BizRiderApply::getAuditTime, now)
                .set(BizRiderApply::getUpdateTime, now));
    }
}
