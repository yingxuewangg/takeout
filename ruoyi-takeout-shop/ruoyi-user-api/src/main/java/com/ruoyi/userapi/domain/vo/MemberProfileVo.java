package com.ruoyi.userapi.domain.vo;

/**
 * 小程序会员资料 VO（头像为完整 URL，数据库只存相对路径）
 *
 * @author 阿婆干饭社
 */
public class MemberProfileVo
{
    /** 用户ID */
    private Long memberId;

    /** 昵称 */
    private String nickname;

    /** 头像完整 URL（后端拼接） */
    private String avatar;

    public Long getMemberId() { return memberId; }
    public void setMemberId(Long memberId) { this.memberId = memberId; }

    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }

    public String getAvatar() { return avatar; }
    public void setAvatar(String avatar) { this.avatar = avatar; }
}
