package com.ruoyi.userapi.domain.vo;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

/**
 * 用户端配送追踪视图（四期 T37/T39）：店铺坐标 + 目的地坐标（地址快照）+ 骑手实时位置 + 配送时间线。
 * 骑手实时位置仅在配送中（status=4）返回；坐标来源 realtime=Redis 实时上报、database=节流落库冗余。
 *
 * @author 阿婆干饭社
 */
public class OrderTrackVo implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 订单ID */
    private Long orderId;

    /** 订单号 */
    private String orderNo;

    /** 订单主状态 */
    private Integer status;

    /** 状态文案 */
    private String statusText;

    /** 履约方式（1堂食 2外卖） */
    private Integer deliveryType;

    /** 实付金额 */
    private BigDecimal payAmount;

    /** 下单时间 */
    private Date createTime;

    /** 店铺（取餐点坐标） */
    private Shop shop;

    /** 目的地（收货地址坐标，来自地址快照；老地址无坐标为 null） */
    private Destination destination;

    /** 骑手（仅配送中返回实时位置；未分配/已送达/已取消为 null） */
    private Rider rider;

    /** 配送时间线 */
    private Timeline timeline;

    /** 店铺（单店架构取 biz_shop_info 一条） */
    public static class Shop implements Serializable
    {
        private static final long serialVersionUID = 1L;

        private String name;
        private BigDecimal longitude;
        private BigDecimal latitude;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }

        public BigDecimal getLongitude() { return longitude; }
        public void setLongitude(BigDecimal longitude) { this.longitude = longitude; }

        public BigDecimal getLatitude() { return latitude; }
        public void setLatitude(BigDecimal latitude) { this.latitude = latitude; }
    }

    /** 目的地 */
    public static class Destination implements Serializable
    {
        private static final long serialVersionUID = 1L;

        private BigDecimal longitude;
        private BigDecimal latitude;
        private String addressText;
        private String contactName;
        private String contactPhone;

        public BigDecimal getLongitude() { return longitude; }
        public void setLongitude(BigDecimal longitude) { this.longitude = longitude; }

        public BigDecimal getLatitude() { return latitude; }
        public void setLatitude(BigDecimal latitude) { this.latitude = latitude; }

        public String getAddressText() { return addressText; }
        public void setAddressText(String addressText) { this.addressText = addressText; }

        public String getContactName() { return contactName; }
        public void setContactName(String contactName) { this.contactName = contactName; }

        public String getContactPhone() { return contactPhone; }
        public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
    }

    /** 骑手信息（配送中返回） */
    public static class Rider implements Serializable
    {
        private static final long serialVersionUID = 1L;

        private String name;
        private String phone;
        /** 实时位置（Redis 失效且库内坐标过期时为 null，前端显示「位置暂不可用」） */
        private Location location;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }

        public String getPhone() { return phone; }
        public void setPhone(String phone) { this.phone = phone; }

        public Location getLocation() { return location; }
        public void setLocation(Location location) { this.location = location; }
    }

    /** 骑手位置 */
    public static class Location implements Serializable
    {
        private static final long serialVersionUID = 1L;

        private BigDecimal longitude;
        private BigDecimal latitude;
        private Date locationTime;
        /** 坐标来源：realtime=Redis 实时上报（90 秒内）；database=节流落库冗余 */
        private String source;

        public BigDecimal getLongitude() { return longitude; }
        public void setLongitude(BigDecimal longitude) { this.longitude = longitude; }

        public BigDecimal getLatitude() { return latitude; }
        public void setLatitude(BigDecimal latitude) { this.latitude = latitude; }

        public Date getLocationTime() { return locationTime; }
        public void setLocationTime(Date locationTime) { this.locationTime = locationTime; }

        public String getSource() { return source; }
        public void setSource(String source) { this.source = source; }
    }

    /** 配送时间线（均为可空，流转到哪一步才有值） */
    public static class Timeline implements Serializable
    {
        private static final long serialVersionUID = 1L;

        /** 商家接单时间 */
        private Date acceptedTime;
        /** 商家出餐时间 */
        private Date readyTime;
        /** 骑手抢单时间 */
        private Date grabTime;
        /** 骑手取餐时间 */
        private Date pickupTime;
        /** 骑手送达时间 */
        private Date deliveredTime;

        public Date getAcceptedTime() { return acceptedTime; }
        public void setAcceptedTime(Date acceptedTime) { this.acceptedTime = acceptedTime; }

        public Date getReadyTime() { return readyTime; }
        public void setReadyTime(Date readyTime) { this.readyTime = readyTime; }

        public Date getGrabTime() { return grabTime; }
        public void setGrabTime(Date grabTime) { this.grabTime = grabTime; }

        public Date getPickupTime() { return pickupTime; }
        public void setPickupTime(Date pickupTime) { this.pickupTime = pickupTime; }

        public Date getDeliveredTime() { return deliveredTime; }
        public void setDeliveredTime(Date deliveredTime) { this.deliveredTime = deliveredTime; }
    }

    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }

    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public String getStatusText() { return statusText; }
    public void setStatusText(String statusText) { this.statusText = statusText; }

    public Integer getDeliveryType() { return deliveryType; }
    public void setDeliveryType(Integer deliveryType) { this.deliveryType = deliveryType; }

    public BigDecimal getPayAmount() { return payAmount; }
    public void setPayAmount(BigDecimal payAmount) { this.payAmount = payAmount; }

    public Date getCreateTime() { return createTime; }
    public void setCreateTime(Date createTime) { this.createTime = createTime; }

    public Shop getShop() { return shop; }
    public void setShop(Shop shop) { this.shop = shop; }

    public Destination getDestination() { return destination; }
    public void setDestination(Destination destination) { this.destination = destination; }

    public Rider getRider() { return rider; }
    public void setRider(Rider rider) { this.rider = rider; }

    public Timeline getTimeline() { return timeline; }
    public void setTimeline(Timeline timeline) { this.timeline = timeline; }
}
