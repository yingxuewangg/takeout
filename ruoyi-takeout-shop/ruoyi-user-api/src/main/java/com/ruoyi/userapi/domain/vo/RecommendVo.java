package com.ruoyi.userapi.domain.vo;

import java.math.BigDecimal;

/**
 * 推荐菜品 VO（四期 T30）。
 * 热度榜与个性化推荐共用：reason 为推荐理由（前端直接展示，如"店里人气 TOP"）。
 *
 * @author 阿婆干饭社
 */
public class RecommendVo
{
    /** 菜品ID */
    private Long goodsId;

    /** 菜品名称 */
    private String name;

    /** 图片完整 URL（前缀拼接后的） */
    private String image;

    /** 当前售价（基础价） */
    private BigDecimal price;

    /** 销量 */
    private Integer sales;

    /** 推荐理由（前端展示） */
    private String reason;

    public Long getGoodsId() { return goodsId; }
    public void setGoodsId(Long goodsId) { this.goodsId = goodsId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getImage() { return image; }
    public void setImage(String image) { this.image = image; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public Integer getSales() { return sales; }
    public void setSales(Integer sales) { this.sales = sales; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
