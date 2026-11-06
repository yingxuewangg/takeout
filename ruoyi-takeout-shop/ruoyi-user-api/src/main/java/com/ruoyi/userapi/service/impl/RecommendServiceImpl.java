package com.ruoyi.userapi.service.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import com.alibaba.fastjson2.JSON;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.userapi.domain.vo.RecommendVo;
import com.ruoyi.userapi.service.RecommendService;
import com.ruoyi.userapi.util.FileUrlBuilder;

/**
 * 智能推荐服务实现（四期 T30）。
 *
 * 相似度矩阵：一次性加载全量行为数据（个人项目量级，秒级完成）构建用户×菜品权重矩阵，
 * 逐菜品计算余弦相似度取 Top-K 写入 Redis hash（field=goodsId）。定时任务每小时重建；
 * Redis 为空时请求内惰性重建兜底（互斥锁防并发重建）。
 *
 * 行为权重：支付订单 3×购买数量（封顶 3，防大宗采购刷相似度）、收藏 2、评分≥4 好评 1。
 *
 * @author 阿婆干饭社
 */
@Service
public class RecommendServiceImpl implements RecommendService
{
    private static final Logger log = LoggerFactory.getLogger(RecommendServiceImpl.class);

    /** Redis key：菜品相似度 Top-K 表（hash，field=goodsId，value=JSON [{g,s}]） */
    private static final String KEY_SIM_HASH = "takeout:reco:sim";

    /** Redis key：相似度矩阵构建时间（yyyyMMddHHmmss，观测用） */
    private static final String KEY_SIM_TIME = "takeout:reco:sim:time";

    /** 行为权重：支付订单（再按购买数量加权） */
    private static final double WEIGHT_ORDER = 3.0;

    /** 订单权重计数的购买数量封顶 */
    private static final int ORDER_QTY_CAP = 3;

    /** 行为权重：收藏 */
    private static final double WEIGHT_FAVORITE = 2.0;

    /** 行为权重：好评（score>=4 且未隐藏） */
    private static final double WEIGHT_COMMENT = 1.0;

    /** 好评分数线 */
    private static final int GOOD_SCORE = 4;

    /** 推荐理由：热度榜 */
    private static final String REASON_HOT = "店里人气 TOP";

    /** 推荐理由：来源=购买（用户已确认的口味信号） */
    private static final String REASON_FROM_ORDER = "根据你的购买口味推荐";

    /** 推荐理由：来源=收藏 */
    private static final String REASON_FROM_FAVORITE = "根据你的收藏推荐";

    /** 推荐理由：来源=好评 */
    private static final String REASON_FROM_COMMENT = "根据你的好评推荐";

    /** 每个菜品保留的相似菜品数 */
    @Value("${takeout.recommend.similar-top-k:20}")
    private int similarTopK;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private FileUrlBuilder fileUrlBuilder;

    /** 相似度矩阵重建互斥锁（定时任务与请求内惰性重建共用） */
    private final Object rebuildLock = new Object();

    @Override
    public List<RecommendVo> hotGoods(int limit)
    {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "select g.id, g.name, g.image, g.price, g.sales from biz_goods g"
                        + " left join biz_category c on c.id = g.category_id"
                        + " where g.status = '1' and c.status = '0' order by g.sales desc, g.id asc limit ?", limit);
        return rows.stream().map(row -> toVo(row, REASON_HOT)).collect(Collectors.toList());
    }

    @Override
    public List<RecommendVo> recommendForMember(Long memberId, int limit)
    {
        // 在售可推荐菜品（已过滤下架与隐藏分类；售罄仍在表内，后续单独排除）
        Map<Long, Map<String, Object>> onSale = onSaleGoodsMap();
        if (onSale.isEmpty())
        {
            return List.of();
        }

        MemberTaste taste = loadMemberTaste(memberId);
        List<RecommendVo> result = new ArrayList<>();
        Set<Long> picked = new HashSet<>();

        // 主路：ItemCF 聚合相似菜品（有交互数据才有意义）
        if (!taste.interactions.isEmpty())
        {
            if (Boolean.FALSE.equals(stringRedisTemplate.hasKey(KEY_SIM_HASH)))
            {
                // 惰性初始化：首次部署或 Redis 被清时当场重建（refreshSimilarity 内部互斥）
                refreshSimilarity();
            }
            accumulateSimilarScore(taste, onSale);
            for (Long goodsId : taste.candidateScore.keySet())
            {
                Map<String, Object> goods = onSale.get(goodsId);
                if (goods == null || picked.contains(goodsId))
                {
                    continue;
                }
                RecommendVo vo = toVo(goods, reasonFor(taste.candidateReason.get(goodsId)));
                result.add(vo);
                picked.add(goodsId);
                if (result.size() >= limit)
                {
                    break;
                }
            }
        }

        // 兜底一：热度榜补齐（排除已购，保证推荐"新菜"）
        if (result.size() < limit)
        {
            for (RecommendVo hot : hotGoods(limit))
            {
                if (picked.contains(hot.getGoodsId()) || taste.purchased.contains(hot.getGoodsId()))
                {
                    continue;
                }
                result.add(hot);
                picked.add(hot.getGoodsId());
                if (result.size() >= limit)
                {
                    break;
                }
            }
        }

        // 兜底二：老用户几乎买遍全店时放开"排除已购"，凑满展示位（已购项排在热度榜尾部）
        if (result.size() < limit)
        {
            for (RecommendVo hot : hotGoods(limit + picked.size()))
            {
                if (picked.contains(hot.getGoodsId()))
                {
                    continue;
                }
                result.add(hot);
                picked.add(hot.getGoodsId());
                if (result.size() >= limit)
                {
                    break;
                }
            }
        }
        return result;
    }

    @Override
    public void refreshSimilarity()
    {
        synchronized (rebuildLock)
        {
            // 1. 用户×菜品 行为矩阵
            Map<Long, Map<Long, Double>> userGoods = loadUserGoodsMatrix();
            if (userGoods.isEmpty())
            {
                log.info("[推荐] 暂无行为数据（新店冷启动），跳过相似度矩阵构建");
                return;
            }
            // 2. 倒排索引：菜品→用户→权重
            Map<Long, Map<Long, Double>> goodsUsers = new HashMap<>();
            for (Map.Entry<Long, Map<Long, Double>> entry : userGoods.entrySet())
            {
                for (Map.Entry<Long, Double> ge : entry.getValue().entrySet())
                {
                    goodsUsers.computeIfAbsent(ge.getKey(), k -> new HashMap<>()).put(entry.getKey(), ge.getValue());
                }
            }
            // 3. 逐菜品余弦相似度取 Top-K
            Map<String, String> simHash = new HashMap<>();
            for (Map.Entry<Long, Map<Long, Double>> entry : goodsUsers.entrySet())
            {
                List<SimItem> top = topSimilar(entry.getKey(), entry.getValue(), userGoods, goodsUsers);
                if (!top.isEmpty())
                {
                    simHash.put(String.valueOf(entry.getKey()), JSON.toJSONString(top));
                }
            }
            if (simHash.isEmpty())
            {
                log.info("[推荐] 行为数据共现不足，未生成相似度条目");
                return;
            }
            stringRedisTemplate.delete(KEY_SIM_HASH);
            stringRedisTemplate.opsForHash().putAll(KEY_SIM_HASH, simHash);
            stringRedisTemplate.opsForValue().set(KEY_SIM_TIME, DateUtils.dateTimeNow());
            log.info("[推荐] 相似度矩阵刷新完成：覆盖菜品 {} 个，行为用户 {} 个", simHash.size(), userGoods.size());
        }
    }

    /** 交互行数据：来源类型（优先级 order > favorite > comment） */
    private static final String TYPE_ORDER = "order";
    private static final String TYPE_FAVORITE = "favorite";
    private static final String TYPE_COMMENT = "comment";

    /**
     * 单个用户的口味画像：交互权重（菜品→权重）、来源类型（菜品→类型）、已购集合。
     * 权重口径与相似度矩阵一致：订单 3×数量(封顶3)、收藏 2、好评 1。
     */
    private static class MemberTaste
    {
        /** 菜品→交互权重，按权重降序遍历（TreeMap 无序，这里用 HashMap + 排序遍历） */
        final Map<Long, Double> interactions = new HashMap<>();

        /** 菜品→首个来源类型（构建时按优先级写入） */
        final Map<Long, String> typeByGoods = new HashMap<>();

        /** 历史已购菜品（推荐"新菜"，排除重复推荐） */
        final Set<Long> purchased = new HashSet<>();

        /** ItemCF 候选打分（构建于 accumulateSimilarScore） */
        final Map<Long, Double> candidateScore = new HashMap<>();

        /** 候选→首个来源类型（打分时按交互权重降序先到先得） */
        final Map<Long, String> candidateReason = new HashMap<>();
    }

    private MemberTaste loadMemberTaste(Long memberId)
    {
        MemberTaste taste = new MemberTaste();
        // 有效订单（1-5；0 未支付、6 已取消不计）
        for (Map<String, Object> row : jdbcTemplate.queryForList(
                "select oi.goods_id, sum(oi.quantity) as qty from biz_order_item oi"
                        + " join biz_order o on o.id = oi.order_id where o.member_id = ? and o.status between 1 and 5"
                        + " group by oi.goods_id", memberId))
        {
            long goodsId = num(row.get("goods_id")).longValue();
            double weight = WEIGHT_ORDER * Math.min(num(row.get("qty")).intValue(), ORDER_QTY_CAP);
            taste.interactions.merge(goodsId, weight, Double::sum);
            taste.typeByGoods.putIfAbsent(goodsId, TYPE_ORDER);
            taste.purchased.add(goodsId);
        }
        for (Map<String, Object> row : jdbcTemplate.queryForList(
                "select goods_id from biz_goods_favorite where member_id = ?", memberId))
        {
            long goodsId = num(row.get("goods_id")).longValue();
            taste.interactions.merge(goodsId, WEIGHT_FAVORITE, Double::sum);
            taste.typeByGoods.putIfAbsent(goodsId, TYPE_FAVORITE);
        }
        for (Map<String, Object> row : jdbcTemplate.queryForList(
                "select goods_id from biz_goods_comment where member_id = ? and score >= ? and status = 0",
                memberId, GOOD_SCORE))
        {
            long goodsId = num(row.get("goods_id")).longValue();
            taste.interactions.merge(goodsId, WEIGHT_COMMENT, Double::sum);
            taste.typeByGoods.putIfAbsent(goodsId, TYPE_COMMENT);
        }
        return taste;
    }

    /**
     * ItemCF 打分：对用户每个交互菜品取 Redis 相似表，加权累加到候选菜品。
     * 候选自动落进 candidateScore/candidateReason，由调用方做排除与排序。
     */
    private void accumulateSimilarScore(MemberTaste taste, Map<Long, Map<String, Object>> onSale)
    {
        List<Map.Entry<Long, Double>> sources = taste.interactions.entrySet().stream()
                .sorted(Map.Entry.<Long, Double>comparingByValue().reversed())
                .collect(Collectors.toList());
        for (Map.Entry<Long, Double> source : sources)
        {
            String json = (String) stringRedisTemplate.opsForHash().get(KEY_SIM_HASH, String.valueOf(source.getKey()));
            if (json == null)
            {
                continue;
            }
            List<SimItem> sims = JSON.parseArray(json, SimItem.class);
            if (sims == null)
            {
                continue;
            }
            for (SimItem sim : sims)
            {
                Long candidate = sim.getG();
                // 排除：已购 / 不在售（下架或隐藏分类） / 售罄
                if (taste.purchased.contains(candidate) || !onSale.containsKey(candidate) || isSoldOut(onSale.get(candidate)))
                {
                    continue;
                }
                taste.candidateScore.merge(candidate, source.getValue() * sim.getS(), Double::sum);
                taste.candidateReason.putIfAbsent(candidate, taste.typeByGoods.getOrDefault(source.getKey(), TYPE_ORDER));
            }
        }
    }

    private String reasonFor(String type)
    {
        switch (type == null ? "" : type)
        {
            case TYPE_ORDER:
                return REASON_FROM_ORDER;
            case TYPE_FAVORITE:
                return REASON_FROM_FAVORITE;
            case TYPE_COMMENT:
                return REASON_FROM_COMMENT;
            default:
                return REASON_HOT;
        }
    }

    /** 在售菜品全表（个人项目量级，单查询全量加载后内存过滤） */
    private Map<Long, Map<String, Object>> onSaleGoodsMap()
    {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "select g.id, g.name, g.image, g.price, g.sales, g.sold_out, g.auto_sold_out from biz_goods g"
                        + " left join biz_category c on c.id = g.category_id"
                        + " where g.status = '1' and c.status = '0'");
        Map<Long, Map<String, Object>> map = new HashMap<>();
        for (Map<String, Object> row : rows)
        {
            map.put(num(row.get("id")).longValue(), row);
        }
        return map;
    }

    private boolean isSoldOut(Map<String, Object> goods)
    {
        return num(goods.get("sold_out")).intValue() == 1 || num(goods.get("auto_sold_out")).intValue() == 1;
    }

    /** 用户×菜品全量行为矩阵（口径与 MemberTaste 一致） */
    private Map<Long, Map<Long, Double>> loadUserGoodsMatrix()
    {
        Map<Long, Map<Long, Double>> userGoods = new HashMap<>();
        for (Map<String, Object> row : jdbcTemplate.queryForList(
                "select o.member_id, oi.goods_id, sum(oi.quantity) as qty from biz_order_item oi"
                        + " join biz_order o on o.id = oi.order_id where o.status between 1 and 5"
                        + " group by o.member_id, oi.goods_id"))
        {
            addWeight(userGoods, num(row.get("member_id")).longValue(), num(row.get("goods_id")).longValue(),
                    WEIGHT_ORDER * Math.min(num(row.get("qty")).intValue(), ORDER_QTY_CAP), TYPE_ORDER);
        }
        for (Map<String, Object> row : jdbcTemplate.queryForList("select member_id, goods_id from biz_goods_favorite"))
        {
            addWeight(userGoods, num(row.get("member_id")).longValue(), num(row.get("goods_id")).longValue(),
                    WEIGHT_FAVORITE, TYPE_FAVORITE);
        }
        for (Map<String, Object> row : jdbcTemplate.queryForList(
                "select member_id, goods_id from biz_goods_comment where score >= ? and status = 0", GOOD_SCORE))
        {
            addWeight(userGoods, num(row.get("member_id")).longValue(), num(row.get("goods_id")).longValue(),
                    WEIGHT_COMMENT, TYPE_COMMENT);
        }
        return userGoods;
    }

    private void addWeight(Map<Long, Map<Long, Double>> userGoods, long memberId, long goodsId, double weight, String type)
    {
        userGoods.computeIfAbsent(memberId, k -> new HashMap<>()).merge(goodsId, weight, Double::sum);
    }

    /** 菜品 goodsId 与其他菜品的余弦相似度 Top-K */
    private List<SimItem> topSimilar(Long goodsId, Map<Long, Double> usersOfA,
            Map<Long, Map<Long, Double>> userGoods, Map<Long, Map<Long, Double>> goodsUsers)
    {
        double normA = norm(usersOfA.values());
        Map<Long, Double> dot = new HashMap<>();
        for (Map.Entry<Long, Double> ue : usersOfA.entrySet())
        {
            Map<Long, Double> goodsOfUser = userGoods.get(ue.getKey());
            if (goodsOfUser == null)
            {
                continue;
            }
            for (Map.Entry<Long, Double> ge : goodsOfUser.entrySet())
            {
                if (ge.getKey().equals(goodsId))
                {
                    continue;
                }
                dot.merge(ge.getKey(), ue.getValue() * ge.getValue(), Double::sum);
            }
        }
        List<SimItem> result = new ArrayList<>();
        for (Map.Entry<Long, Double> e : dot.entrySet())
        {
            double normB = norm(goodsUsers.getOrDefault(e.getKey(), Map.of()).values());
            if (normA <= 0 || normB <= 0)
            {
                continue;
            }
            result.add(new SimItem(e.getKey(), Math.round(e.getValue() / (normA * normB) * 10000.0) / 10000.0));
        }
        result.sort((a, b) -> Double.compare(b.getS(), a.getS()));
        return result.size() > similarTopK ? new ArrayList<>(result.subList(0, similarTopK)) : result;
    }

    private double norm(Iterable<Double> weights)
    {
        double sum = 0;
        for (Double w : weights)
        {
            sum += w * w;
        }
        return Math.sqrt(sum);
    }

    private RecommendVo toVo(Map<String, Object> row, String reason)
    {
        RecommendVo vo = new RecommendVo();
        vo.setGoodsId(num(row.get("id")).longValue());
        vo.setName((String) row.get("name"));
        vo.setImage(fileUrlBuilder.build((String) row.get("image")));
        vo.setPrice(new java.math.BigDecimal(row.get("price").toString()));
        vo.setSales(num(row.get("sales")).intValue());
        vo.setReason(reason);
        return vo;
    }

    private Number num(Object value)
    {
        return value instanceof Number ? (Number) value : 0;
    }

    /** 相似条目（Redis JSON：{"g":菜品ID,"s":相似度}） */
    public static class SimItem
    {
        private long g;
        private double s;

        public SimItem() {}

        public SimItem(long g, double s)
        {
            this.g = g;
            this.s = s;
        }

        public long getG() { return g; }
        public void setG(long g) { this.g = g; }

        public double getS() { return s; }
        public void setS(double s) { this.s = s; }
    }
}
