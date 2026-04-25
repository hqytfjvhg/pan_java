package com.imooc.pan.server.modules.user;

import com.imooc.pan.core.exception.RPanBusinessException;
import com.imooc.pan.core.utils.JwtUtil;
import com.imooc.pan.server.RPanServerLauncher;
import com.imooc.pan.server.modules.user.constants.UserConstants;
import com.imooc.pan.server.modules.user.context.*;
import com.imooc.pan.server.modules.user.service.IUserService;
import com.imooc.pan.server.modules.user.vo.LoginVo;
import com.imooc.pan.server.modules.user.vo.UserInfoVO;
import org.apache.commons.lang3.StringUtils;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;

/**
 * 用户模块单元测试类
 * @author hqy
 * @create 2023/6/14
 */
@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = RPanServerLauncher.class)
@Transactional //不会污染数据库,单元测试完成后进行回滚操作
public class UserTest {

    @Autowired
    private IUserService iUserService;

    /**
     * 测试成功注册用户信息
     */
    @Test
    public void testRegisterUser(){
        UserRegisterContext context = createUserRegisterContext();
        Long register = iUserService.register(context);
        Assert.isTrue(register.longValue() > 0);
    }

    /**
     * 测试重复用户名称注册幂等
     */
    @Test(expected = RPanBusinessException.class)
    public void testRegisterDuplicateUsername(){
        UserRegisterContext userRegisterContext = createUserRegisterContext();
        Long register = iUserService.register(userRegisterContext);
        Assert.isTrue(register.longValue() > 0);
        iUserService.register(userRegisterContext);

    }

    /**
     * 测试登录成功
     */
    @Test
    public void loginSuccess(){
        //用户注册
        UserRegisterContext userRegisterContext = createUserRegisterContext();
        Long register = iUserService.register(userRegisterContext);
        Assert.isTrue(register.longValue() > 0);

        UserLoginContext userLoginContext = createUserLoginContext();
        LoginVo loginVo = iUserService.login(userLoginContext);
        String accessToken = loginVo.getToken();
        Assert.isTrue(StringUtils.isNotBlank(accessToken));

    }

    /**
     *测试用户名错误
     */
    @Test(expected = RPanBusinessException.class)
    public void wrongUserName(){
        //用户注册
        UserRegisterContext userRegisterContext = createUserRegisterContext();
        Long register = iUserService.register(userRegisterContext);
        Assert.isTrue(register.longValue() > 0);

        UserLoginContext userLoginContext = createUserLoginContext();
        userLoginContext.setUsername(userLoginContext.getUsername() + "_change");
        LoginVo loginVo = iUserService.login(userLoginContext);
        String accessToken = loginVo.getToken();
        Assert.isTrue(StringUtils.isNotBlank(accessToken));
    }

    /**
     *测试密码错误
     */
    @Test(expected = RPanBusinessException.class)
    public void wrongPassword(){
        //用户注册
        UserRegisterContext userRegisterContext = createUserRegisterContext();
        Long register = iUserService.register(userRegisterContext);
        Assert.isTrue(register.longValue() > 0);

        UserLoginContext userLoginContext = createUserLoginContext();
        userLoginContext.setPassword(userLoginContext.getPassword()+"_change");
        LoginVo loginVo = iUserService.login(userLoginContext);
        String accessToken = loginVo.getToken();
        Assert.isTrue(StringUtils.isNotBlank(accessToken));
    }


    /**
     * 用户成功登出
     */
    @Test
    public void exitSuccess() {
        UserRegisterContext context = createUserRegisterContext();
        Long register = iUserService.register(context);
        cn.hutool.core.lang.Assert.isTrue(register.longValue() > 0L);

        UserLoginContext userLoginContext = createUserLoginContext();
        LoginVo loginVo = iUserService.login(userLoginContext);
        String accessToken = loginVo.getToken();

        cn.hutool.core.lang.Assert.isTrue(StringUtils.isNotBlank(accessToken));
        //解析token来获取用户id  因为我们是把用户id作为这个claimValue的
        Long userId = (Long) JwtUtil.analyzeToken(accessToken, UserConstants.LOGIN_USER_ID);

        iUserService.exit(userId);
    }

    /**
     * 校验用户名称通过
     */
    @Test
    public void checkUsernameSuccess() {
        UserRegisterContext context = createUserRegisterContext();
        Long register = iUserService.register(context);
        cn.hutool.core.lang.Assert.isTrue(register.longValue() > 0L);

        CheckUsernameContext checkUsernameContext = new CheckUsernameContext();
        checkUsernameContext.setUsername(USERNAME);
        String question = iUserService.checkUsername(checkUsernameContext);
        cn.hutool.core.lang.Assert.isTrue(StringUtils.isNotBlank(question));
    }

    /**
     * 校验用户名称失败-没有查询到该用户
     */
    @Test(expected = RPanBusinessException.class)
    public void checkUsernameNotExist() {
        UserRegisterContext context = createUserRegisterContext();
        Long register = iUserService.register(context);
        cn.hutool.core.lang.Assert.isTrue(register.longValue() > 0L);

        CheckUsernameContext checkUsernameContext = new CheckUsernameContext();
        checkUsernameContext.setUsername(USERNAME + "_change");
        iUserService.checkUsername(checkUsernameContext);
    }


    /**
     * 校验用户密保问题答案通过
     */
    @Test
    public void checkAnswerSuccess() {
        UserRegisterContext context = createUserRegisterContext();
        Long register = iUserService.register(context);
        cn.hutool.core.lang.Assert.isTrue(register.longValue() > 0L);

        CheckAnswerContext checkAnswerContext = new CheckAnswerContext();
        checkAnswerContext.setUsername(USERNAME);
        checkAnswerContext.setQuestion(QUESTION);
        checkAnswerContext.setAnswer(ANSWER);

        String token = iUserService.checkAnswer(checkAnswerContext);

        cn.hutool.core.lang.Assert.isTrue(StringUtils.isNotBlank(token));
    }

    /**
     * 校验用户密保问题答案失败
     */
    @Test(expected = RPanBusinessException.class)
    public void checkAnswerFail() {
        UserRegisterContext context = createUserRegisterContext();
        Long register = iUserService.register(context);
        cn.hutool.core.lang.Assert.isTrue(register.longValue() > 0L);

        CheckAnswerContext checkAnswerContext = new CheckAnswerContext();
        checkAnswerContext.setUsername(USERNAME);
        checkAnswerContext.setQuestion(QUESTION);
        checkAnswerContext.setAnswer(ANSWER + "_change");

        iUserService.checkAnswer(checkAnswerContext);
    }


    /**
     * 正常重置用户密码
     */
    @Test
    public void resetPasswordSuccess() {
        //注册一个用户
        UserRegisterContext context = createUserRegisterContext();
        Long register = iUserService.register(context);
        cn.hutool.core.lang.Assert.isTrue(register.longValue() > 0L);

        //构建密保上下文对象
        CheckAnswerContext checkAnswerContext = new CheckAnswerContext();
        checkAnswerContext.setUsername(USERNAME);
        checkAnswerContext.setQuestion(QUESTION);
        checkAnswerContext.setAnswer(ANSWER);
        //校验密保成功后会返回一个临时token
        String token = iUserService.checkAnswer(checkAnswerContext);
        cn.hutool.core.lang.Assert.isTrue(StringUtils.isNotBlank(token));
        //重置密码
        ResetPasswordContext resetPasswordContext = new ResetPasswordContext();
        resetPasswordContext.setUsername(USERNAME);
        resetPasswordContext.setPassword(PASSWORD + "_change");
        resetPasswordContext.setToken(token);

        iUserService.resetPassword(resetPasswordContext);
    }

    /**
     * 用户重置密码失败-token异常
     */
    @Test(expected = RPanBusinessException.class)
    public void resetPasswordTokenError() {
        UserRegisterContext context = createUserRegisterContext();
        Long register = iUserService.register(context);
        cn.hutool.core.lang.Assert.isTrue(register.longValue() > 0L);

        CheckAnswerContext checkAnswerContext = new CheckAnswerContext();
        checkAnswerContext.setUsername(USERNAME);
        checkAnswerContext.setQuestion(QUESTION);
        checkAnswerContext.setAnswer(ANSWER);

        String token = iUserService.checkAnswer(checkAnswerContext);

        cn.hutool.core.lang.Assert.isTrue(StringUtils.isNotBlank(token));

        ResetPasswordContext resetPasswordContext = new ResetPasswordContext();
        resetPasswordContext.setUsername(USERNAME);
        resetPasswordContext.setPassword(PASSWORD + "_change");
        resetPasswordContext.setToken(token + "_change");
        iUserService.resetPassword(resetPasswordContext);
    }

    /**
     * 正常在线修改密码
     */
    @Test
    public void changePasswordSuccess() {
        UserRegisterContext context = createUserRegisterContext();
        //注册成功后把用户的id返回给前端
        Long register = iUserService.register(context);
        cn.hutool.core.lang.Assert.isTrue(register.longValue() > 0L);

        ChangePasswordContext changePasswordContext = new ChangePasswordContext();
        changePasswordContext.setUserId(register);
        changePasswordContext.setOldPassword(PASSWORD);
        changePasswordContext.setNewPassword(PASSWORD + "_change");

        iUserService.changePassword(changePasswordContext);
    }

    /**
     * 修改密码失败-旧密码错误
     */
    @Test(expected = RPanBusinessException.class)
    public void changePasswordFailByWrongOldPassword() {
        UserRegisterContext context = createUserRegisterContext();
        Long register = iUserService.register(context);
        cn.hutool.core.lang.Assert.isTrue(register.longValue() > 0L);

        ChangePasswordContext changePasswordContext = new ChangePasswordContext();
        changePasswordContext.setUserId(register);
        changePasswordContext.setOldPassword(PASSWORD + "_change");
        changePasswordContext.setNewPassword(PASSWORD + "_change");

        iUserService.changePassword(changePasswordContext);
    }

    /**
     * 查询用户基本信息
     */
    @Test
    public void testQueryUserInfo() {

        UserRegisterContext context = createUserRegisterContext();
        Long register = iUserService.register(context);
        cn.hutool.core.lang.Assert.isTrue(register.longValue() > 0L);

        UserInfoVO userInfoVO = iUserService.info(register);
        System.out.println(userInfoVO.toString());
        cn.hutool.core.lang.Assert.notNull(userInfoVO);
    }




    /**********************************************************************************/

    private final static String USERNAME = "ljmljm";
    private final static String PASSWORD = "123456789";
    private final static String QUESTION = "question";
    private final static String ANSWER = "answer";


    /**
     * 构建注册用户上下文信息
     * @return
     */
    private UserRegisterContext createUserRegisterContext(){
        UserRegisterContext context = new UserRegisterContext();
        context.setUsername(USERNAME);
        context.setPassword(PASSWORD);
        context.setQuestion("question");
        context.setAnswer("answer");
        return context;
    }

    /**
     * 构建用户登录上下文信息
     * @return
     */
    private UserLoginContext createUserLoginContext(){
        UserLoginContext userLoginContext = new UserLoginContext();
        userLoginContext.setUsername(USERNAME);
        userLoginContext.setPassword(PASSWORD);
        return userLoginContext;
    }

}
