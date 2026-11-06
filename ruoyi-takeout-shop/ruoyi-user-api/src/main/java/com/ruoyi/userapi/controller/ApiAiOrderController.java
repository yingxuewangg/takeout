package com.ruoyi.userapi.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.userapi.config.ApiMemberContext;
import com.ruoyi.userapi.domain.vo.AiOrderChatVo;
import com.ruoyi.userapi.service.AiOrderService;

/**
 * AI 点单接口（四期 T32）。
 *
 * 全部要求会员登录态：POST /api/ai/order/chat 对话点单、GET /draft 草稿、
 * POST /confirm 确认入购（落真实购物车）、POST /clear 清空草稿。
 * 注意与既有订单接口 ApiOrderController（/api/order）无关。
 *
 * @author 阿婆干饭社
 */
@RestController
@RequestMapping("/api/ai/order")
public class ApiAiOrderController extends BaseController
{
    @Autowired
    private AiOrderService aiOrderService;

    /** AI 点单对话（点单意图进草稿单，不直接动购物车） */
    @PostMapping("/chat")
    public AjaxResult chat(@RequestBody ChatBody body)
    {
        if (body == null || StringUtils.isEmpty(body.question))
        {
            throw new ServiceException("请输入你想吃的菜");
        }
        Long memberId = ApiMemberContext.requireMemberId();
        AiOrderChatVo vo = aiOrderService.orderChat(memberId, body.sessionNo, body.question);
        return success(vo);
    }

    /** 当前草稿单 */
    @GetMapping("/draft")
    public AjaxResult draft()
    {
        Long memberId = ApiMemberContext.requireMemberId();
        return success(aiOrderService.getDraft(memberId));
    }

    /** 确认草稿单：逐项加入真实购物车 */
    @PostMapping("/confirm")
    public AjaxResult confirm()
    {
        Long memberId = ApiMemberContext.requireMemberId();
        return success(aiOrderService.confirmDraft(memberId));
    }

    /** 清空草稿单 */
    @PostMapping("/clear")
    public AjaxResult clear()
    {
        Long memberId = ApiMemberContext.requireMemberId();
        aiOrderService.clearDraft(memberId);
        return success();
    }

    /** 点单对话请求体 */
    public static class ChatBody
    {
        private String sessionNo;

        private String question;

        public String getSessionNo() { return sessionNo; }
        public void setSessionNo(String sessionNo) { this.sessionNo = sessionNo; }

        public String getQuestion() { return question; }
        public void setQuestion(String question) { this.question = question; }
    }
}
