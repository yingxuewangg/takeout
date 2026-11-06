package com.ruoyi.userapi.service;

import java.util.List;
import com.ruoyi.userapi.domain.vo.RecommendVo;

/**
 * 智能推荐服务（四期 T30）。
 *
 * 混合推荐方案：
 *   主路 ItemCF——用户×菜品行为矩阵（支付订单按数量加权=3、收藏=2、评分≥4 好评=1），
 *   菜品间余弦相似度，Top-K 相似表缓存 Redis（定时任务每小时重建）；
 *   请求时从用户交互菜品聚合相似菜品，排除已购/售罄/下架，不足以销量热度榜兜底；
 *   新用户冷启动=纯热度榜。
 *
 * @author 阿婆干饭社
 */
public interface RecommendService
{
    /** 销量热度榜（游客可用的兜底推荐） */
    List<RecommendVo> hotGoods(int limit);

    /** 个性化推荐（ItemCF + 热度兜底；无行为数据时退化为热度榜） */
    List<RecommendVo> recommendForMember(Long memberId, int limit);

    /** 重建相似度矩阵并写入 Redis（定时任务与请求内惰性初始化共用，内部互斥） */
    void refreshSimilarity();
}
