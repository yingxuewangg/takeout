package com.ruoyi.userapi.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import com.ruoyi.common.constant.HttpStatus;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.userapi.domain.BizMember;
import com.ruoyi.userapi.domain.vo.MemberProfileVo;
import com.ruoyi.userapi.mapper.BizMemberMapper;
import com.ruoyi.userapi.service.ApiMemberService;
import com.ruoyi.userapi.util.FileUrlBuilder;

/**
 * 小程序会员资料服务实现：昵称/头像更新（头像库内只存相对路径，返回前拼完整 URL）。
 *
 * @author 阿婆干饭社
 */
@Service
public class ApiMemberServiceImpl implements ApiMemberService
{
    /** 昵称最大长度（超出截断，避免异常长文本入库） */
    private static final int NICKNAME_MAX_LEN = 20;

    @Autowired
    private BizMemberMapper memberMapper;

    @Autowired
    private FileUrlBuilder fileUrlBuilder;

    @Override
    public MemberProfileVo updateProfile(Long memberId, String nickname, String avatar)
    {
        BizMember member = memberMapper.selectById(memberId);
        if (member == null)
        {
            throw new ServiceException("用户不存在", HttpStatus.UNAUTHORIZED);
        }
        boolean changed = false;
        if (StringUtils.hasText(nickname))
        {
            String n = nickname.trim();
            if (n.length() > NICKNAME_MAX_LEN)
            {
                n = n.substring(0, NICKNAME_MAX_LEN);
            }
            if (!n.equals(member.getNickname()))
            {
                member.setNickname(n);
                changed = true;
            }
        }
        if (StringUtils.hasText(avatar))
        {
            String a = avatar.trim();
            if (!a.equals(member.getAvatar()))
            {
                member.setAvatar(a);
                changed = true;
            }
        }
        if (changed)
        {
            member.setUpdateTime(DateUtils.getNowDate());
            memberMapper.updateById(member);
        }

        MemberProfileVo vo = new MemberProfileVo();
        vo.setMemberId(member.getId());
        vo.setNickname(member.getNickname());
        vo.setAvatar(fileUrlBuilder.build(member.getAvatar()));
        return vo;
    }
}
