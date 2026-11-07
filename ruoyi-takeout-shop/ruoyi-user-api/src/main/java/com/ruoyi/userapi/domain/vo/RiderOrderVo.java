package com.ruoyi.userapi.domain.vo;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

/**
 * 骑手订单视图（四期 T36/T38）：进行中（3/4）与历史（5/6）配送单信息，
 * 时间线取自 biz_order_delivery（抢单/取餐/送达）。
 *
 * @author 阿婆干饭社
 */
public class RiderOrderVo implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 订单ID */
    private Long orderId;

    /** 订单号 */
    private String orderNo;

    /** 订单主状态（3已出餐待取餐 4配送中 5已完成 6已取消） */
    private Integer status;

    /** 状态文案 */
    private String statusText;

    /** 实付金额 */
    private BigDecimal payAmount;

    /** 收货人 */
    private String contactName;

    /** 联系电话 */
    private String contactPhone;

    /** 收货地址（省市区+详址拼接） */
    private String addressText;

    /** 菜品摘要 */
    private String goodsSummary;

    /** 抢单时间（biz_order_delivery.grab_time） */
    private Date grabTime;

    /** 取餐时间（pickup_time；商家端代操作时为 null） */
    private Date pickupTime;

    /** 送达时间（delivered_time） */
    private Date deliveredTime;

    /** 下单时间 */
    private Date createTime;

    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }

    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public String getStatusText() { return statusText; }
    public void setStatusText(String statusText) { this.statusText = statusText; }

    public BigDecimal getPayAmount() { return payAmount; }
    public void setPayAmount(BigDecimal payAmount) { this.payAmount = payAmount; }

    public String getContactName() { return contactName; }
    public void setContactName(String contactName) { this.contactName = contactName; }

    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }

    public String getAddressText() { return addressText; }
    public void setAddressText(String addressText) { this.addressText = addressText; }

    public String getGoodsSummary() { return goodsSummary; }
    public void setGoodsSummary(String goodsSummary) { this.goodsSummary = goodsSummary; }

    public Date getGrabTime() { return grabTime; }
    public void setGrabTime(Date grabTime) { this.grabTime = grabTime; }

    public Date getPickupTime() { return pickupTime; }
    public void setPickupTime(Date pickupTime) { this.pickupTime = pickupTime; }

    public Date getDeliveredTime() { return deliveredTime; }
    public void setDeliveredTime(Date deliveredTime) { this.deliveredTime = deliveredTime; }

    public Date getCreateTime() { return createTime; }
    public void setCreateTime(Date createTime) { this.createTime = createTime; }
}
