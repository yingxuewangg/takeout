-- =============================================================
-- 四期补充（T40）：骑手申请（小程序「申请成为骑手」→ 商家端审核绑定）
-- 内容：
--   1) biz_rider_apply 骑手申请表（会员提交姓名/电话，商家审核通过后自动写入 biz_rider）
-- 说明：
--   - member_id 不做唯一约束：同一会员被拒绝后可再次申请（业务层保证同一时间仅一条待审核）
--   - status：0=待审核 1=已通过 2=已拒绝
--   - 审核通过时写入 biz_rider（member_id 唯一索引兜底重复绑定），并把 rider_id 回填到本表
-- =============================================================
USE takeout;
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `biz_rider_apply` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '申请ID',
  `member_id` bigint NOT NULL COMMENT '申请会员ID（biz_member.id）',
  `real_name` varchar(32) NOT NULL COMMENT '申请人姓名',
  `phone` varchar(20) DEFAULT '' COMMENT '申请人电话',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '审核状态（0待审核 1已通过 2已拒绝）',
  `audit_remark` varchar(200) DEFAULT '' COMMENT '审核备注/拒绝原因',
  `rider_id` bigint DEFAULT NULL COMMENT '审核通过后生成的骑手ID（biz_rider.id）',
  `audit_by` varchar(64) DEFAULT '' COMMENT '审核人账号',
  `audit_time` datetime DEFAULT NULL COMMENT '审核时间',
  `create_time` datetime DEFAULT NULL COMMENT '提交时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_rider_apply_member` (`member_id`),
  KEY `idx_rider_apply_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='骑手申请（T40：小程序申请，商家端审核绑定）';

-- 复查
SELECT COUNT(*) AS apply_table_ready FROM information_schema.tables
WHERE table_schema = 'takeout' AND table_name = 'biz_rider_apply';
