package com.ruoyi.merchant.domain;

import java.io.Serializable;
import java.util.Date;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

/**
 * 骑手申请（T40）：小程序端会员提交「申请成为骑手」，商家端审核。
 * 审核通过后写入 biz_rider 完成绑定，并把生成的骑手ID回填到本表。
 *
 * @author 阿婆干饭社
 */
@TableName("biz_rider_apply")
public class BizRiderApply implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 申请ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 申请会员ID（biz_member.id） */
    private Long memberId;

    /** 申请人姓名 */
    private String realName;

    /** 申请人电话 */
    private String phone;

    /** 审核状态（0待审核 1已通过 2已拒绝） */
    private Integer status;

    /** 审核备注/拒绝原因 */
    private String auditRemark;

    /** 审核通过后生成的骑手ID（biz_rider.id） */
    private Long riderId;

    /** 审核人账号 */
    private String auditBy;

    /** 审核时间 */
    private Date auditTime;

    /** 提交时间 */
    private Date createTime;

    /** 更新时间 */
    private Date updateTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getMemberId() { return memberId; }
    public void setMemberId(Long memberId) { this.memberId = memberId; }

    public String getRealName() { return realName; }
    public void setRealName(String realName) { this.realName = realName; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public String getAuditRemark() { return auditRemark; }
    public void setAuditRemark(String auditRemark) { this.auditRemark = auditRemark; }

    public Long getRiderId() { return riderId; }
    public void setRiderId(Long riderId) { this.riderId = riderId; }

    public String getAuditBy() { return auditBy; }
    public void setAuditBy(String auditBy) { this.auditBy = auditBy; }

    public Date getAuditTime() { return auditTime; }
    public void setAuditTime(Date auditTime) { this.auditTime = auditTime; }

    public Date getCreateTime() { return createTime; }
    public void setCreateTime(Date createTime) { this.createTime = createTime; }

    public Date getUpdateTime() { return updateTime; }
    public void setUpdateTime(Date updateTime) { this.updateTime = updateTime; }
}
