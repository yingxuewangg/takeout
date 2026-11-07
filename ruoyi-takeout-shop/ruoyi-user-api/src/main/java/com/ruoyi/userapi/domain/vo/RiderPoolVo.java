package com.ruoyi.userapi.domain.vo;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

/**
 * 骑手抢单大厅列表项（四期 T36/T38）：已出餐待取餐（status=3）的外卖单摘要。
 *
 * @author 阿婆干饭社
 */
public class RiderPoolVo implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 订单ID */
    private Long orderId;

    /** 订单号 */
    private String orderNo;

    /** 实付金额 */
    private BigDecimal payAmount;

    /** 配送费 */
    private BigDecimal deliveryFee;

    /** 收货人 */
    private String contactName;

    /** 联系电话（骑手配送联系需要，不脱敏） */
    private String contactPhone;

    /** 收货地址（省市区+详址拼接） */
    private String addressText;

    /** 菜品摘要（"商品A x2、商品B x1"，最多展示 3 个） */
    private String goodsSummary;

    /** 店铺到收货地址的直线距离（公里，一位小数；任一坐标缺失为 null） */
    private BigDecimal distanceKm;

    /** 下单时间 */
    private Date createTime;

    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }

    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }

    public BigDecimal getPayAmount() { return payAmount; }
    public void setPayAmount(BigDecimal payAmount) { this.payAmount = payAmount; }

    public BigDecimal getDeliveryFee() { return deliveryFee; }
    public void setDeliveryFee(BigDecimal deliveryFee) { this.deliveryFee = deliveryFee; }

    public String getContactName() { return contactName; }
    public void setContactName(String contactName) { this.contactName = contactName; }

    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }

    public String getAddressText() { return addressText; }
    public void setAddressText(String addressText) { this.addressText = addressText; }

    public String getGoodsSummary() { return goodsSummary; }
    public void setGoodsSummary(String goodsSummary) { this.goodsSummary = goodsSummary; }

    public BigDecimal getDistanceKm() { return distanceKm; }
    public void setDistanceKm(BigDecimal distanceKm) { this.distanceKm = distanceKm; }

    public Date getCreateTime() { return createTime; }
    public void setCreateTime(Date createTime) { this.createTime = createTime; }
}
