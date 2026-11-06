package com.ruoyi.userapi.domain.vo;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * AI 点单草稿确认结果（四期 T32）。
 *
 * 逐项复用 ApiCartService.addToCart 落真实购物车：成功项移出草稿、失败项保留在草稿并带原因，
 * 便于用户调整后再次确认。
 *
 * @author 阿婆干饭社
 */
public class AiOrderConfirmVo implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 成功加入购物车的明细 */
    private List<Added> added = new ArrayList<>();

    /** 加入失败的明细与原因（保留在草稿单中） */
    private List<AiOrderChatVo.Rejected> failed = new ArrayList<>();

    public List<Added> getAdded() { return added; }
    public void setAdded(List<Added> added) { this.added = added; }

    public List<AiOrderChatVo.Rejected> getFailed() { return failed; }
    public void setFailed(List<AiOrderChatVo.Rejected> failed) { this.failed = failed; }

    /** 成功加入购物车的条目 */
    public static class Added implements Serializable
    {
        private static final long serialVersionUID = 1L;

        private String goodsName;

        private Integer quantity;

        public Added() {}

        public Added(String goodsName, Integer quantity)
        {
            this.goodsName = goodsName;
            this.quantity = quantity;
        }

        public String getGoodsName() { return goodsName; }
        public void setGoodsName(String goodsName) { this.goodsName = goodsName; }

        public Integer getQuantity() { return quantity; }
        public void setQuantity(Integer quantity) { this.quantity = quantity; }
    }
}
