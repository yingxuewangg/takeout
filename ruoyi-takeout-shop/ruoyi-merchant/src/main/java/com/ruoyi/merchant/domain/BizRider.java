package com.ruoyi.merchant.domain;

import java.io.Serializable;
import java.util.Date;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

/**
 * 骑手档案（四期 T36）：商家端把会员绑定为骑手，member_id 唯一（一个会员最多一个骑手身份）。
 * 小程序端按登录会员的 member_id 命中本表判定骑手身份（ApiRiderService.profile 分流依据）。
 *
 * @author 阿婆干饭社
 */
@TableName("biz_rider")
public class BizRider implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 骑手ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 绑定会员ID（唯一：biz_member.id） */
    private Long memberId;

    /** 骑手姓名（商家端填写，抢单大厅/配送展示用） */
    private String riderName;

    /** 骑手电话 */
    private String riderPhone;

    /** 接单开关（1接单中 0已暂停；暂停后骑手接口拒绝抢单/取餐/送达） */
    private Integer accepting;

    /** 创建时间 */
    private Date createTime;

    /** 更新时间 */
    private Date updateTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getMemberId() { return memberId; }
    public void setMemberId(Long memberId) { this.memberId = memberId; }

    public String getRiderName() { return riderName; }
    public void setRiderName(String riderName) { this.riderName = riderName; }

    public String getRiderPhone() { return riderPhone; }
    public void setRiderPhone(String riderPhone) { this.riderPhone = riderPhone; }

    public Integer getAccepting() { return accepting; }
    public void setAccepting(Integer accepting) { this.accepting = accepting; }

    public Date getCreateTime() { return createTime; }
    public void setCreateTime(Date createTime) { this.createTime = createTime; }

    public Date getUpdateTime() { return updateTime; }
    public void setUpdateTime(Date updateTime) { this.updateTime = updateTime; }
}
