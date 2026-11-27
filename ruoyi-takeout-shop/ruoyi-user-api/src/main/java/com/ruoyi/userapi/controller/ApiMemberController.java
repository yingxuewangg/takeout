package com.ruoyi.userapi.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.userapi.config.ApiMemberContext;
import com.ruoyi.userapi.domain.vo.MemberProfileVo;
import com.ruoyi.userapi.service.ApiMemberService;

/**
 * 小程序端会员资料接口（/api 前缀，走小程序登录态）。
 *
 * @author 阿婆干饭社
 */
@RestController
@RequestMapping("/api/member")
public class ApiMemberController extends BaseController
{
    @Autowired
    private ApiMemberService apiMemberService;

    /**
     * 更新当前登录会员昵称/头像（欢迎页确认微信头像昵称时调用）。
     *
     * @param body {nickname, avatar}；avatar 为上传接口返回的相对路径，均可不传（不传则不改）
     * @return {memberId, nickname, avatar(完整URL)}
     */
    @PostMapping("/profile")
    public AjaxResult updateProfile(@RequestBody ProfileBody body)
    {
        Long memberId = ApiMemberContext.requireMemberId();
        MemberProfileVo vo = apiMemberService.updateProfile(memberId, body.getNickname(), body.getAvatar());
        return success(vo);
    }

    /** 更新资料请求体 */
    public static class ProfileBody
    {
        private String nickname;
        private String avatar;

        public String getNickname() { return nickname; }
        public void setNickname(String nickname) { this.nickname = nickname; }

        public String getAvatar() { return avatar; }
        public void setAvatar(String avatar) { this.avatar = avatar; }
    }
}
