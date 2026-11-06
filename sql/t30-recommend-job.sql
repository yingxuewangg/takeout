-- =============================================================
-- 四期 T30：智能推荐相似度矩阵定时刷新任务
-- 依赖：ruoyi-takeout-job.sql（sys_job 表 + 现有阿婆干饭社任务行）
-- 幂等性说明：相似度矩阵为全量重建后整体覆盖写 Redis，重复调度无副作用；
--             已存在同 invoke_target 任务时请勿重复插入
-- =============================================================
USE takeout;

insert into sys_job (job_name, job_group, invoke_target, cron_expression, misfire_policy, concurrent, status, create_by, create_time, remark)
values ('阿婆干饭社-推荐相似度矩阵刷新', 'DEFAULT', 'takeoutRecommendTask.refreshSimilarity', '0 0 * * * ?', '3', '1', '0', 'admin', sysdate(), '四期T30：ItemCF 相似度矩阵每小时重建并写入 Redis（幂等）');
