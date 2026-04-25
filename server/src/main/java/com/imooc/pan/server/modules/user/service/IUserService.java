package com.imooc.pan.server.modules.user.service;

import com.imooc.pan.server.modules.user.context.*;
import com.imooc.pan.server.modules.user.entity.RPanUser;
import com.baomidou.mybatisplus.extension.service.IService;
import com.imooc.pan.server.modules.user.po.ResetQuestionAndAnswerPo;
import com.imooc.pan.server.modules.user.po.UserMailPo;
import com.imooc.pan.server.modules.user.vo.LoginVo;
import com.imooc.pan.server.modules.user.vo.UserInfoVO;

/**
* @author hqy
* @description 针对表【r_pan_user(用户信息表)】的数据库操作Service
* @createDate 2024-02-14 10:09:20
*/
public interface IUserService extends IService<RPanUser> {

    /**
     * 用户注册方法
     * @param userRegisterContext
     * @return
     */
    Long register(UserRegisterContext userRegisterContext);

    /**
     * 用户登陆
     * @param userLoginContext
     * @return
     */
    LoginVo login(UserLoginContext userLoginContext);

    /**
     * 用户退出登录
     * @param userId
     */
    void exit(Long userId);

    /**
     * 校验用户名
     * @param checkUsernameContext
     * @return
     */
    String checkUsername(CheckUsernameContext checkUsernameContext);

    /**
     * 校验密保答案
     * @param checkAnswerContext
     * @return 生成的临时token
     */
    String checkAnswer(CheckAnswerContext checkAnswerContext);

    /**
     * 重置用户密码
     * @param resetPasswordContext
     */
    void resetPassword(ResetPasswordContext resetPasswordContext);

    /**
     * 在线修改密码
     * @param changePasswordContext
     */
    void changePassword(ChangePasswordContext changePasswordContext);

    /**
     * 查询在线用户的基本信息
     * @param userId
     * @return
     */
    UserInfoVO info(Long userId);

    /**
     * 生成验证码并且把验证码发送到用户的邮箱，用于邮箱绑定校验
     * @param userMailPo
     * @return
     */
    boolean getBindEmailVerificationCode(UserMailPo userMailPo);


    /**
     * 为登录用户进行邮箱绑定
     * @param userMailPo
     * @return
     */
    boolean bindEmailToUser(UserMailPo userMailPo);


    /**
     * 获取使用邮箱登录的验证码
     * @param userMailPo
     * @return
     */
    boolean getLoginVerificationCodeByEmail(UserMailPo userMailPo);


    /**
     * 通过邮箱进行登录
     * @param userMailPo
     * @return
     */
    LoginVo loginByEmail(UserMailPo userMailPo);


    /**
     * 登录用户在线重置自己的问题和密保答案
     * @param resetQuestionAndAnswerPo
     * @return
     */
    boolean resetQuestionAndAnswer(ResetQuestionAndAnswerPo resetQuestionAndAnswerPo);


}
