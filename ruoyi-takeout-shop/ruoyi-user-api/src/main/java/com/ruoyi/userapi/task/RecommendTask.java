package com.ruoyi.userapi.task;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.ruoyi.userapi.service.RecommendService;

/**
 * 推荐定时任务（四期 T30）。
 * sys_job invokeTarget：takeoutRecommendTask.refreshSimilarity（每小时整点，禁并发）。
 *
 * @author 阿婆干饭社
 */
@Component("takeoutRecommendTask")
public class RecommendTask
{
    private static final Logger log = LoggerFactory.getLogger(RecommendTask.class);

    @Autowired
    private RecommendService recommendService;

    /**
     * ItemCF 相似度矩阵定时刷新（写入 Redis takeout:reco:sim）。
     * 幂等：全量重建后整体覆盖写；失败仅记日志，下一轮调度自动重试。
     */
    public void refreshSimilarity()
    {
        try
        {
            recommendService.refreshSimilarity();
        }
        catch (Exception e)
        {
            log.error("[推荐] 相似度矩阵定时刷新失败", e);
        }
    }
}
