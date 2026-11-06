package com.ruoyi.userapi.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.userapi.domain.BizAiChatMessage;
import com.ruoyi.userapi.domain.BizAiChatSession;
import com.ruoyi.userapi.domain.vo.AiChatVo;
import com.ruoyi.userapi.domain.vo.AiOrderChatVo;
import com.ruoyi.userapi.domain.vo.AiOrderConfirmVo;
import com.ruoyi.userapi.domain.vo.AiOrderDraftVo;
import com.ruoyi.userapi.service.ApiCartService;
import com.ruoyi.userapi.service.AiOrderService;

/**
 * AI 点单服务实现（四期 T32）。
 *
 * 在问答链路（继承 AiChatServiceImpl：会话/历史/RAG/落库全部复用）之上叠加点单协议：
 *   1. system 提示词注入【点单协议】与【当前草稿单】，模型按协议行输出点单意图
 *   2. 服务端逐行解析协议 → 与在售菜品精确匹配（绝不信任模型报价，单价一律查库）
 *      —— 售罄/多规格/查无此菜进 rejected，通过的并入草稿单（Redis，30 分钟 TTL）
 *   3. 回复正文剥离协议行后照常落会话消息，多轮可继续追问
 *   4. confirmDraft 逐项复用 ApiCartService.addToCart 落真实购物车，
 *      每项独立校验（在售/售罄/限量库存），失败项保留在草稿便于调整后重试
 *
 * 未确认前草稿零数据库写入；草稿只存 goodsId+数量，不存在金额落库问题。
 *
 * @author 阿婆干饭社
 */
@Service("aiOrderServiceImpl")
public class AiOrderServiceImpl extends AiChatServiceImpl implements AiOrderService
{
    private static final Logger log = LoggerFactory.getLogger(AiOrderServiceImpl.class);

    /** 草稿单 Redis Key 前缀（按会员隔离） */
    private static final String DRAFT_KEY_PREFIX = "takeout:ai:order:draft:";

    /** 草稿单有效期：30 分钟未确认自动过期（零数据库写入，过期即丢弃） */
    private static final Duration DRAFT_TTL = Duration.ofMinutes(30);

    /** 单个菜品在草稿中的数量上限（与购物车 MAX_QUANTITY 语义对齐） */
    private static final int MAX_QTY = 99;

    /** 点单指令：加菜行 */
    private static final Pattern ADD_LINE =
            Pattern.compile("^\\s*【ADD_ITEM】\\s*(.+?)\\s*[|｜]\\s*(.{1,8}?)\\s*$");

    /** 点单指令：移除行（顾客说"去掉 XX"时由模型输出） */
    private static final Pattern REMOVE_LINE =
            Pattern.compile("^\\s*【REMOVE_ITEM】\\s*(.+?)\\s*$");

    /** 菜品名清洗：剥离模型可能包裹的引号/书名号/空白 */
    private static final Pattern NAME_NOISE = Pattern.compile("[「」『』\\[\\]\"'“”‘’《》<>\\s]");

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private ApiCartService apiCartService;

    /** 父类 jdbcTemplate 为 private，点单侧自持一个用于菜品匹配查询 */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Override
    public AiOrderChatVo orderChat(Long memberId, String sessionNo, String question)
    {
        if (!StringUtils.hasText(question))
        {
            throw new ServiceException("请输入你想吃的菜");
        }
        String q = question.trim();
        if (q.length() > 500)
        {
            throw new ServiceException("输入过长，请控制在 500 字以内");
        }
        long start = System.currentTimeMillis();

        // 1. 会话与历史（完全复用问答链路）
        BizAiChatSession session = getOrCreateSession(memberId, sessionNo, q);
        List<BizAiChatMessage> history = messageMapper.selectList(new LambdaQueryWrapper<BizAiChatMessage>()
                .eq(BizAiChatMessage::getSessionId, session.getId())
                .orderByDesc(BizAiChatMessage::getId)
                .last("limit " + (historyRounds * 2)));
        java.util.Collections.reverse(history);

        List<Document> hits = retrieve(q);
        List<AiChatVo.Reference> references = toReferences(hits);

        // 2. system 提示词 = 问答提示词 + 点单协议 + 当前草稿单（多轮有上下文）
        AiOrderDraftVo draftBefore = readDraft(memberId);
        String systemPrompt = buildOrderSystemPrompt(hits, draftBefore);
        List<Message> messages = new ArrayList<>();
        messages.add(new SystemMessage(systemPrompt));
        for (BizAiChatMessage h : history)
        {
            if (BizAiChatMessage.ROLE_USER.equals(h.getRole()))
            {
                messages.add(new UserMessage(h.getContent()));
            }
            else if (BizAiChatMessage.ROLE_ASSISTANT.equals(h.getRole()))
            {
                messages.add(new AssistantMessage(h.getContent()));
            }
        }
        messages.add(new UserMessage(q));

        String answer;
        try
        {
            answer = chatClient.prompt().messages(messages).call().content();
        }
        catch (Exception e)
        {
            log.error("[AI点单] 模型调用失败：member={} question={}", memberId, q, e);
            throw new ServiceException("AI 助手暂时无法回答，请稍后再试（" + shortMsg(e) + "）");
        }
        if (!StringUtils.hasText(answer))
        {
            answer = "抱歉，我没能组织出回答，请换个说法再问一次。";
        }
        long costMs = System.currentTimeMillis() - start;

        // 3. 解析点单协议 → 与在售菜品精确匹配 → 并入草稿
        ParseResult parsed = parseProtocolLines(answer);
        MatchOutcome outcome = matchAndMerge(memberId, draftBefore, parsed);

        String cleanAnswer = parsed.cleanAnswer;
        if (!StringUtils.hasText(cleanAnswer))
        {
            cleanAnswer = outcome.accepted.isEmpty()
                    ? "好的～想点什么直接告诉我菜名和数量就行。"
                    : "好的，已记下你想点的菜品，确认后即可加入购物车～";
        }

        // 4. 落库：用户消息 + 剥离协议后的回复（会话记录保持自然语言）
        Date now = DateUtils.getNowDate();
        saveMessage(session.getId(), BizAiChatMessage.ROLE_USER, q, null, costMs, now);
        saveMessage(session.getId(), BizAiChatMessage.ROLE_ASSISTANT, cleanAnswer,
                references.isEmpty() ? null : JSON.toJSONString(references), costMs, now);

        BizAiChatSession sessionUpdate = new BizAiChatSession();
        sessionUpdate.setId(session.getId());
        sessionUpdate.setMessageCount((session.getMessageCount() == null ? 0 : session.getMessageCount()) + 2);
        sessionUpdate.setLastActiveTime(now);
        sessionUpdate.setUpdateTime(now);
        sessionMapper.updateById(sessionUpdate);

        // 5. 草稿有变化才写 Redis（刷新 TTL）
        if (outcome.changed)
        {
            writeDraft(memberId, outcome.draft);
        }

        AiOrderChatVo vo = new AiOrderChatVo();
        vo.setSessionNo(session.getSessionNo());
        vo.setAnswer(cleanAnswer);
        vo.setReferences(references);
        vo.setDraft(outcome.draft);
        vo.setRejected(outcome.rejected);
        vo.setCostMs(costMs);
        log.info("[AI点单] member={} session={} 受意={} 拒单={} 草稿={}项 耗时={}ms", memberId,
                session.getSessionNo(), outcome.accepted.size(), outcome.rejected.size(),
                outcome.draft.getItems().size(), costMs);
        return vo;
    }

    @Override
    public AiOrderDraftVo getDraft(Long memberId)
    {
        AiOrderDraftVo draft = readDraft(memberId);
        return draft == null ? new AiOrderDraftVo() : draft;
    }

    @Override
    public AiOrderConfirmVo confirmDraft(Long memberId)
    {
        AiOrderDraftVo draft = readDraft(memberId);
        if (draft == null || draft.getItems().isEmpty())
        {
            throw new ServiceException("当前没有待确认的菜品");
        }
        AiOrderConfirmVo vo = new AiOrderConfirmVo();
        List<AiOrderDraftVo.Item> remain = new ArrayList<>();
        for (AiOrderDraftVo.Item item : draft.getItems())
        {
            try
            {
                // 规格/口味走菜品详情页，AI 点单默认整菜直加（specId/flavor 均空）
                apiCartService.addToCart(memberId, item.getGoodsId(), null, null, item.getQuantity());
                vo.getAdded().add(new AiOrderConfirmVo.Added(item.getGoodsName(), item.getQuantity()));
            }
            catch (ServiceException e)
            {
                // 售罄/库存不足等：保留在草稿并带原因，用户可去详情页处理或再次确认
                vo.getFailed().add(new AiOrderChatVo.Rejected(item.getGoodsName(), e.getMessage()));
                remain.add(item);
            }
        }
        if (remain.isEmpty())
        {
            clearDraft(memberId);
        }
        else
        {
            draft.setItems(remain);
            recalcTotals(draft);
            writeDraft(memberId, draft);
        }
        log.info("[AI点单] 草稿确认：member={} 加入={} 失败={}", memberId,
                vo.getAdded().size(), vo.getFailed().size());
        return vo;
    }

    @Override
    public void clearDraft(Long memberId)
    {
        stringRedisTemplate.delete(draftKey(memberId));
    }

    // ------------------------------------------------------------------ 内部方法

    /**
     * 组装点单 system 提示词：问答提示词打底（含在售菜品/知识库），再追加点单协议
     * 与当前草稿单（让模型知道草稿里已有什么，支持"再来一份/去掉盖饭"类追加修改）。
     */
    private String buildOrderSystemPrompt(List<Document> hits, AiOrderDraftVo draft)
    {
        StringBuilder sb = new StringBuilder(super.buildSystemPrompt(hits));
        sb.append("\n【点单协议】\n");
        sb.append("顾客可能会直接点菜。当且仅当顾客明确想点某道在售菜品时，在回复正文的最末尾、每道菜单独成行输出点单指令：\n");
        sb.append("【ADD_ITEM】菜品名|数量\n");
        sb.append("规则：\n");
        sb.append("1. 菜品名必须与【当前在售菜品】中的名称完全一致，不要自创或改写菜名；数量为正整数（\"一份\"=1、\"两份\"=2）。\n");
        sb.append("2. 标注（今日已售罄）的菜品不要输出点单指令，直接告知今日已售罄。\n");
        sb.append("3. 标注（多规格）的菜品不要输出点单指令，请顾客到菜品详情页选择规格和口味。\n");
        sb.append("4. 不在【当前在售菜品】列表中的菜品不要输出点单指令，直接说明暂时没有这道菜。\n");
        sb.append("5. 不要输出价格、小计或合计，金额由系统按真实价格计算并展示给顾客。\n");
        sb.append("6. 顾客要求去掉草稿单里的某道菜时，输出移除指令：\n【REMOVE_ITEM】菜品名\n");
        sb.append("7. 纯咨询、闲聊或问答（没有点菜意图）时，绝对不要输出任何点单指令。\n");
        sb.append("8. 回复正文要用口语告诉顾客当前记下了什么（菜名和份数），保持亲切简洁。\n");

        sb.append("\n【当前草稿单】\n");
        if (draft == null || draft.getItems().isEmpty())
        {
            sb.append("（空）\n");
        }
        else
        {
            for (AiOrderDraftVo.Item item : draft.getItems())
            {
                sb.append("- ").append(item.getGoodsName()).append(" x").append(item.getQuantity()).append("\n");
            }
            sb.append("（顾客确认后会一并加入购物车）\n");
        }
        return sb.toString();
    }

    /** 协议行解析结果：剥离协议行后的正文 + 点单/移除意图（保持出现顺序） */
    private static class ParseResult
    {
        String cleanAnswer;
        final List<String[]> addIntents = new ArrayList<>();
        final List<String> removeIntents = new ArrayList<>();
    }

    /** 逐行解析【ADD_ITEM】/【REMOVE_ITEM】，其余行拼回正文 */
    private ParseResult parseProtocolLines(String answer)
    {
        ParseResult result = new ParseResult();
        StringBuilder body = new StringBuilder();
        for (String line : answer.split("\\r?\\n"))
        {
            Matcher add = ADD_LINE.matcher(line);
            Matcher remove = REMOVE_LINE.matcher(line);
            if (add.matches())
            {
                result.addIntents.add(new String[] { stripNameNoise(add.group(1)), add.group(2) });
            }
            else if (remove.matches())
            {
                result.removeIntents.add(stripNameNoise(remove.group(1)));
            }
            else
            {
                body.append(line).append("\n");
            }
        }
        String clean = body.toString().trim();
        result.cleanAnswer = clean.isEmpty() ? null : clean;
        return result;
    }

    /** 匹配与合并结果 */
    private static class MatchOutcome
    {
        final List<AiOrderChatVo.Rejected> rejected = new ArrayList<>();
        final List<AiOrderDraftVo.Item> accepted = new ArrayList<>();
        AiOrderDraftVo draft;
        boolean changed;
    }

    /**
     * 点单意图与在售菜品精确匹配（查库定价），通过的并入草稿单。
     * 匹配失败的三种原因：查无此菜 / 今日已售罄 / 多规格需到详情页。
     */
    private MatchOutcome matchAndMerge(Long memberId, AiOrderDraftVo draftBefore, ParseResult parsed)
    {
        MatchOutcome outcome = new MatchOutcome();
        AiOrderDraftVo draft = draftBefore == null ? new AiOrderDraftVo() : draftBefore;
        Map<Long, AiOrderDraftVo.Item> byGoods = new LinkedHashMap<>();
        for (AiOrderDraftVo.Item item : draft.getItems())
        {
            byGoods.put(item.getGoodsId(), item);
        }

        // 移除意图先行（顾客改主意）
        for (String removeName : parsed.removeIntents)
        {
            boolean removed = byGoods.values().removeIf(
                    item -> item.getGoodsName() != null && item.getGoodsName().equals(removeName));
            if (removed)
            {
                outcome.changed = true;
            }
        }

        if (!parsed.addIntents.isEmpty())
        {
            Map<String, Map<String, Object>> goodsByName = loadOnSaleGoodsByName();
            for (String[] intent : parsed.addIntents)
            {
                String name = intent[0];
                if (!StringUtils.hasText(name))
                {
                    continue;
                }
                Map<String, Object> goods = goodsByName.get(name);
                if (goods == null)
                {
                    outcome.rejected.add(new AiOrderChatVo.Rejected(name, "没有找到这道菜（请对照菜单名称）"));
                    continue;
                }
                boolean soldOut = "1".equals(String.valueOf(goods.get("sold_out")))
                        || "1".equals(String.valueOf(goods.get("auto_sold_out")));
                if (soldOut)
                {
                    outcome.rejected.add(new AiOrderChatVo.Rejected(name, "今日已售罄"));
                    continue;
                }
                long specCnt = ((Number) goods.getOrDefault("spec_cnt", 0)).longValue();
                if (specCnt > 0)
                {
                    outcome.rejected.add(new AiOrderChatVo.Rejected(name, "该菜品有多种规格，请到菜品详情页选择"));
                    continue;
                }
                int qty = parseQuantity(intent[1]);
                Long goodsId = ((Number) goods.get("id")).longValue();
                AiOrderDraftVo.Item item = byGoods.get(goodsId);
                if (item == null)
                {
                    item = new AiOrderDraftVo.Item();
                    item.setGoodsId(goodsId);
                    item.setGoodsName(name);
                    item.setQuantity(0);
                    item.setUnitPrice((BigDecimal) goods.get("price"));
                    item.setSubtotal(BigDecimal.ZERO);
                    byGoods.put(goodsId, item);
                    outcome.accepted.add(item);
                }
                item.setQuantity(Math.min(MAX_QTY, item.getQuantity() + qty));
                outcome.changed = true;
            }
        }

        // 重建有序明细与合计
        draft.setItems(new ArrayList<>(byGoods.values()));
        recalcTotals(draft);
        outcome.draft = draft;
        return outcome;
    }

    /** 在售菜品索引（含多规格计数）：key = 菜品名（trim 后精确匹配） */
    private Map<String, Map<String, Object>> loadOnSaleGoodsByName()
    {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "select g.id, g.name, g.price, g.sold_out, g.auto_sold_out, "
                        + "(select count(*) from biz_goods_spec s where s.goods_id = g.id) as spec_cnt "
                        + "from biz_goods g join biz_category c on c.id = g.category_id "
                        + "where g.status = '1' and c.status = '0'");
        Map<String, Map<String, Object>> map = new HashMap<>();
        for (Map<String, Object> row : rows)
        {
            String name = String.valueOf(row.get("name")).trim();
            map.put(name, row);
        }
        return map;
    }

    /** 重算草稿件数与参考合计（单价以草稿时点查库值为准，确认入购时后端还会再校验） */
    private void recalcTotals(AiOrderDraftVo draft)
    {
        int totalQty = 0;
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (AiOrderDraftVo.Item item : draft.getItems())
        {
            BigDecimal price = item.getUnitPrice() == null ? BigDecimal.ZERO : item.getUnitPrice();
            BigDecimal subtotal = price.multiply(BigDecimal.valueOf(item.getQuantity()));
            item.setSubtotal(subtotal);
            totalQty += item.getQuantity();
            totalAmount = totalAmount.add(subtotal);
        }
        draft.setTotalQuantity(totalQty);
        draft.setTotalAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));
    }

    /** 数量解析：阿拉伯数字优先，其次容忍"两份/三份"等中文数量词，兜底 1 */
    private int parseQuantity(String token)
    {
        String t = token == null ? "" : token.trim();
        if (StringUtils.hasText(t))
        {
            String digits = t.replaceAll("[^0-9]", "");
            if (!digits.isEmpty())
            {
                try
                {
                    int n = Integer.parseInt(digits);
                    if (n > 0)
                    {
                        return Math.min(n, MAX_QTY);
                    }
                }
                catch (NumberFormatException ignored)
                {
                }
            }
            int cn = chineseToNumber(t);
            if (cn > 0)
            {
                return Math.min(cn, MAX_QTY);
            }
        }
        return 1;
    }

    /** 简易中文数字解析（一~九十九，覆盖点餐常用区间） */
    private int chineseToNumber(String t)
    {
        String s = NAME_NOISE.matcher(t).replaceAll("");
        s = s.replace("份", "").replace("个", "").replace("碗", "").trim();
        if (s.isEmpty())
        {
            return 0;
        }
        Map<Character, Integer> digit = new HashMap<>();
        digit.put('零', 0); digit.put('一', 1); digit.put('二', 2); digit.put('两', 2);
        digit.put('三', 3); digit.put('四', 4); digit.put('五', 5);
        digit.put('六', 6); digit.put('七', 7); digit.put('八', 8); digit.put('九', 9);
        if (s.length() == 1)
        {
            Integer v = digit.get(s.charAt(0));
            if (v != null)
            {
                return v;
            }
            if (s.charAt(0) == '十')
            {
                return 10;
            }
            return 0;
        }
        // 形如 X十 / X十Y / 十Y
        int tenIdx = s.indexOf('十');
        if (tenIdx < 0)
        {
            return 0;
        }
        Integer tens = tenIdx == 0 ? 1 : digit.get(s.charAt(0));
        Integer ones = tenIdx == s.length() - 1 ? 0 : digit.get(s.charAt(tenIdx + 1));
        if (tens == null || ones == null)
        {
            return 0;
        }
        return tens * 10 + ones;
    }

    /** 剥离模型可能包裹在菜名外的引号、书名号与空白 */
    private String stripNameNoise(String name)
    {
        return name == null ? null : NAME_NOISE.matcher(name).replaceAll("").trim();
    }

    // ------------------------------------------------------------------ 草稿存取

    private String draftKey(Long memberId)
    {
        return DRAFT_KEY_PREFIX + memberId;
    }

    private AiOrderDraftVo readDraft(Long memberId)
    {
        try
        {
            String json = stringRedisTemplate.opsForValue().get(draftKey(memberId));
            return StringUtils.hasText(json) ? JSON.parseObject(json, AiOrderDraftVo.class) : null;
        }
        catch (Exception e)
        {
            log.warn("[AI点单] 草稿读取失败（按空草稿处理）：{}", e.getMessage());
            return null;
        }
    }

    private void writeDraft(Long memberId, AiOrderDraftVo draft)
    {
        try
        {
            stringRedisTemplate.opsForValue().set(draftKey(memberId), JSON.toJSONString(draft), DRAFT_TTL);
        }
        catch (Exception e)
        {
            log.error("[AI点单] 草稿写入失败：member={}", memberId, e);
        }
    }
}
