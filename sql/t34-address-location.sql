-- =============================================================
-- 四期 T34：地址簿增加经纬度（腾讯地图选点）
-- 目的：外卖地址选点存 GCJ-02 坐标，作为骑手追踪的目的地坐标来源
-- 兼容性：坐标可空——老地址未选点时照常下单，订单地址快照不带坐标字段
-- =============================================================
USE takeout;

ALTER TABLE biz_address
    ADD COLUMN longitude decimal(10,6) DEFAULT NULL COMMENT '经度（腾讯地图选点，GCJ-02）' AFTER detail,
    ADD COLUMN latitude decimal(10,6) DEFAULT NULL COMMENT '纬度（腾讯地图选点，GCJ-02）' AFTER longitude;
