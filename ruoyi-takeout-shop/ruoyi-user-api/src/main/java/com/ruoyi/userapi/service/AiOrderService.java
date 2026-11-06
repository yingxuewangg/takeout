package com.ruoyi.userapi.service;

import com.ruoyi.userapi.domain.vo.AiOrderChatVo;
import com.ruoyi.userapi.domain.vo.AiOrderConfirmVo;
import com.ruoyi.userapi.domain.vo.AiOrderDraftVo;

/**
 * AI 点单服务（四期 T32）。
 *
 * 在「问问阿婆」问答基础上升级点单能力：模型按【ADD_ITEM】协议输出点单意图，
 * 服务端按在售菜品严格匹配并查库定价（绝不信任模型报价），草稿单存 Redis；
 * 确认后逐项复用现有加购链路落真实购物车，未确认前零数据库写入。
 *
 * @author 阿婆干饭社
 */
public interface AiOrderService
{
    /**
     * AI 点单对话：沿用 RAG 问答链路 + 点单协议，解析点单意图并入草稿单。
     *
     * @param memberId 会员ID
     * @param sessionNo 会话标识（可空，为空则新建）
     * @param question 用户输入
     * @return 回复 + 草稿单 + 未受理意图
     */
    AiOrderChatVo orderChat(Long memberId, String sessionNo, String question);

    /** 查看当前草稿单（无则返回空草稿） */
    AiOrderDraftVo getDraft(Long memberId);

    /**
     * 确认草稿单：逐项复用 ApiCartService.addToCart 落真实购物车。
     * 成功项移出草稿、失败项保留并带原因。
     */
    AiOrderConfirmVo confirmDraft(Long memberId);

    /** 清空草稿单 */
    void clearDraft(Long memberId);
}
