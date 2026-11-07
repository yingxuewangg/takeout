-- =============================================================
-- 四期 T36：骑手配送（商家端绑定骑手 + 骑手抢单 + 配送单时间线）
-- 内容：
--   1) biz_rider 骑手档案表（member_id 唯一绑定，商家端维护）
--   2) biz_order_delivery 订单配送单表（一单一行：抢单/取餐/送达时间线 + T37 骑手坐标冗余）
--   3) biz_order 加 rider_id 列（配送归属；堂食恒 NULL，可空兼容历史数据）
--   4) sys_menu 骑手管理菜单 5110-5114（幂等：先删后插；5070/5080/5090/5100 已占用，取 5110）
-- 店铺经纬度复用一期 biz_shop_info.longitude/latitude，无需新增列
-- =============================================================
USE takeout;
SET NAMES utf8mb4;

-- 1. 骑手档案
CREATE TABLE IF NOT EXISTS `biz_rider` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '骑手ID',
  `member_id` bigint NOT NULL COMMENT '绑定会员ID（biz_member.id，唯一：一个会员最多一个骑手身份）',
  `rider_name` varchar(32) NOT NULL COMMENT '骑手姓名（商家端填写，抢单大厅/配送展示用）',
  `rider_phone` varchar(20) DEFAULT '' COMMENT '骑手电话',
  `accepting` tinyint NOT NULL DEFAULT '1' COMMENT '接单开关（1接单中 0已暂停；暂停后骑手接口拒绝抢单/取餐/送达）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_biz_rider_member` (`member_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='骑手档案（四期 T36：商家端把会员绑定为骑手）';

-- 2. 订单配送单（唯一约束 uk_order_id：一单最多一条配送记录）
CREATE TABLE IF NOT EXISTS `biz_order_delivery` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '配送单ID',
  `order_id` bigint NOT NULL COMMENT '订单ID（唯一）',
  `order_no` varchar(32) NOT NULL COMMENT '订单号（冗余，便于查日志）',
  `rider_id` bigint NOT NULL COMMENT '接单骑手ID（biz_rider.id）',
  `grab_time` datetime DEFAULT NULL COMMENT '抢单时间',
  `pickup_time` datetime DEFAULT NULL COMMENT '骑手确认取餐时间',
  `delivered_time` datetime DEFAULT NULL COMMENT '骑手确认送达时间',
  `rider_longitude` decimal(10,6) DEFAULT NULL COMMENT '骑手最近上报经度（T37 节流落库冗余）',
  `rider_latitude` decimal(10,6) DEFAULT NULL COMMENT '骑手最近上报纬度（T37）',
  `location_time` datetime DEFAULT NULL COMMENT '骑手最近坐标上报时间（T37）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间（即抢单时间）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_biz_delivery_order` (`order_id`),
  KEY `idx_biz_delivery_rider` (`rider_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订单配送单（四期 T36/T37：抢单/取餐/送达时间线与骑手坐标冗余）';

-- 3. 订单表加骑手归属列（可空：未分配/历史单/堂食为 NULL）
ALTER TABLE `biz_order`
    ADD COLUMN `rider_id` bigint DEFAULT NULL COMMENT '接单骑手ID（biz_rider.id；NULL=未分配，堂食恒 NULL）' AFTER `address_snapshot`;

-- 4. 管理端菜单：骑手管理（幂等：先删后插；admin 超管自动拥有全部权限）
DELETE FROM sys_menu WHERE menu_id BETWEEN 5110 AND 5114;
insert into sys_menu values('5110', '骑手管理', '5000', '10', 'rider', 'merchant/rider/index', '', '', 1, 0, 'C', '0', '0', 'merchant:rider:list', 'peoples', 'admin', sysdate(), '', null, '骑手绑定与接单开关管理');
insert into sys_menu values('5111', '骑手查询', '5110', '1', '', '', '', '', 1, 0, 'F', '0', '0', 'merchant:rider:query', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('5112', '骑手新增', '5110', '2', '', '', '', '', 1, 0, 'F', '0', '0', 'merchant:rider:add', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('5113', '骑手编辑', '5110', '3', '', '', '', '', 1, 0, 'F', '0', '0', 'merchant:rider:edit', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('5114', '骑手删除', '5110', '4', '', '', '', '', 1, 0, 'F', '0', '0', 'merchant:rider:remove', '#', 'admin', sysdate(), '', null, '');

-- 复查
SELECT menu_id, menu_name, parent_id, perms FROM sys_menu WHERE menu_id BETWEEN 5110 AND 5114 ORDER BY menu_id;
