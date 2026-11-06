package com.ruoyi.userapi.domain.vo;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * AI 点单草稿单（四期 T32）。
 *
 * 草稿单存 Redis（30 分钟 TTL），未确认前零数据库写入；
 * 单价/合计为草稿时点的参考值（查库所得），确认入购时以后端实时校验为准。
 *
 * @author 阿婆干饭社
 */
public class AiOrderDraftVo implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 草稿明细 */
    private List<Item> items = new ArrayList<>();

    /** 菜品总件数 */
    private Integer totalQuantity = 0;

    /** 参考合计金额（元） */
    private BigDecimal totalAmount = BigDecimal.ZERO;

    public List<Item> getItems() { return items; }
    public void setItems(List<Item> items) { this.items = items; }

    public Integer getTotalQuantity() { return totalQuantity; }
    public void setTotalQuantity(Integer totalQuantity) { this.totalQuantity = totalQuantity; }

    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }

    /** 草稿明细行 */
    public static class Item implements Serializable
    {
        private static final long serialVersionUID = 1L;

        private Long goodsId;

        private String goodsName;

        private Integer quantity;

        /** 草稿时点的参考单价（元） */
        private BigDecimal unitPrice;

        /** 参考小计（元） */
        private BigDecimal subtotal;

        public Long getGoodsId() { return goodsId; }
        public void setGoodsId(Long goodsId) { this.goodsId = goodsId; }

        public String getGoodsName() { return goodsName; }
        public void setGoodsName(String goodsName) { this.goodsName = goodsName; }

        public Integer getQuantity() { return quantity; }
        public void setQuantity(Integer quantity) { this.quantity = quantity; }

        public BigDecimal getUnitPrice() { return unitPrice; }
        public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }

        public BigDecimal getSubtotal() { return subtotal; }
        public void setSubtotal(BigDecimal subtotal) { this.subtotal = subtotal; }
    }
}
