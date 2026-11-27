package com.ruoyi.userapi.service;

import com.ruoyi.userapi.domain.vo.MemberProfileVo;

/**
 * 小程序会员资料服务接口
 *
 * @author 阿婆干饭社
 */
public interface ApiMemberService
{
    /**
     * 更新当前登录会员的昵称/头像（头像传相对路径，仅非空时更新）
     *
     * @param memberId 会员ID
     * @param nickname 新昵称（空则不修改）
     * @param avatar   新头像相对路径（空则不修改）
     * @return 更新后的会员资料（头像已拼完整 URL）
     */
    MemberProfileVo updateProfile(Long memberId, String nickname, String avatar);
}
