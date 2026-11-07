package com.ruoyi.merchant.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

/**
 * 订单配送单（四期 T36/T37）：骑手抢单即创建（一单一行，order_id 唯一），
 * 记录抢单/取餐/送达时间线；T37 骑手定位上报节流落库时冗余最近坐标与上报时间。
 *
 * @author 阿婆干饭社
 */
@TableName("biz_order_delivery")
public class BizOrderDelivery implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 配送单ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 订单ID（唯一） */
    private Long orderId;

    /** 订单号（冗余，便于查日志） */
    private String orderNo;

    /** 接单骑手ID（biz_rider.id） */
    private Long riderId;

    /** 抢单时间 */
    private Date grabTime;

    /** 骑手确认取餐时间 */
    private Date pickupTime;

    /** 骑手确认送达时间 */
    private Date deliveredTime;

    /** 骑手最近上报经度（T37 节流落库冗余） */
    private BigDecimal riderLongitude;

    /** 骑手最近上报纬度（T37） */
    private BigDecimal riderLatitude;

    /** 骑手最近坐标上报时间（T37） */
    private Date locationTime;

    /** 创建时间（即抢单时间） */
    private Date createTime;

    /** 更新时间 */
    private Date updateTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }

    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }

    public Long getRiderId() { return riderId; }
    public void setRiderId(Long riderId) { this.riderId = riderId; }

    public Date getGrabTime() { return grabTime; }
    public void setGrabTime(Date grabTime) { this.grabTime = grabTime; }

    public Date getPickupTime() { return pickupTime; }
    public void setPickupTime(Date pickupTime) { this.pickupTime = pickupTime; }

    public Date getDeliveredTime() { return deliveredTime; }
    public void setDeliveredTime(Date deliveredTime) { this.deliveredTime = deliveredTime; }

    public BigDecimal getRiderLongitude() { return riderLongitude; }
    public void setRiderLongitude(BigDecimal riderLongitude) { this.riderLongitude = riderLongitude; }

    public BigDecimal getRiderLatitude() { return riderLatitude; }
    public void setRiderLatitude(BigDecimal riderLatitude) { this.riderLatitude = riderLatitude; }

    public Date getLocationTime() { return locationTime; }
    public void setLocationTime(Date locationTime) { this.locationTime = locationTime; }

    public Date getCreateTime() { return createTime; }
    public void setCreateTime(Date createTime) { this.createTime = createTime; }

    public Date getUpdateTime() { return updateTime; }
    public void setUpdateTime(Date updateTime) { this.updateTime = updateTime; }
}
