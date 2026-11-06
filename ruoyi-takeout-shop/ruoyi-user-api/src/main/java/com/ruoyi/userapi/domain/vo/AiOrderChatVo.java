package com.ruoyi.userapi.domain.vo;

import java.io.Serializable;
import java.util.List;

/**
 * AI 点单对话返回（四期 T32）。
 *
 * answer 为剥离点单协议行后的自然语言回复；draft 为服务端按在售菜品严格匹配、
 * 查库定价后生成的草稿单；rejected 为无法自动加入的点单意图与原因（售罄/多规格/查无此菜）。
 *
 * @author 阿婆干饭社
 */
public class AiOrderChatVo implements Serializable
{
    private static final long serialVersionUID = 1L;

    private String sessionNo;

    /** 自然语言回复（已剥离【ADD_ITEM】协议行） */
    private String answer;

    /** 命中的知识片段（沿用问答的 RAG 引用） */
    private List<AiChatVo.Reference> references;

    /** 当前草稿单（本次可能累计了新菜品） */
    private AiOrderDraftVo draft;

    /** 未能加入草稿的点单意图及原因 */
    private List<Rejected> rejected;

    /** 模型耗时（毫秒） */
    private Long costMs;

    public String getSessionNo() { return sessionNo; }
    public void setSessionNo(String sessionNo) { this.sessionNo = sessionNo; }

    public String getAnswer() { return answer; }
    public void setAnswer(String answer) { this.answer = answer; }

    public List<AiChatVo.Reference> getReferences() { return references; }
    public void setReferences(List<AiChatVo.Reference> references) { this.references = references; }

    public AiOrderDraftVo getDraft() { return draft; }
    public void setDraft(AiOrderDraftVo draft) { this.draft = draft; }

    public List<Rejected> getRejected() { return rejected; }
    public void setRejected(List<Rejected> rejected) { this.rejected = rejected; }

    public Long getCostMs() { return costMs; }
    public void setCostMs(Long costMs) { this.costMs = costMs; }

    /** 未能加入草稿的条目 */
    public static class Rejected implements Serializable
    {
        private static final long serialVersionUID = 1L;

        private String goodsName;

        private String reason;

        public Rejected() {}

        public Rejected(String goodsName, String reason)
        {
            this.goodsName = goodsName;
            this.reason = reason;
        }

        public String getGoodsName() { return goodsName; }
        public void setGoodsName(String goodsName) { this.goodsName = goodsName; }

        public String getReason() { return reason; }
        public void setReason(String reason) { this.reason = reason; }
    }
}
