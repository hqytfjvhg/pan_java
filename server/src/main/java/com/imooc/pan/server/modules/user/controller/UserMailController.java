package com.imooc.pan.server.modules.user.controller;

import com.imooc.pan.core.response.R;
import com.imooc.pan.server.common.annotation.LoginIgnore;
import com.imooc.pan.server.modules.user.po.UserMailPo;
import com.imooc.pan.server.modules.user.service.IUserService;
import com.imooc.pan.server.modules.user.vo.LoginVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * @Author: LJM
 * @Date: 2024/1/20
 * @Description:
 **/
@RestController
@RequestMapping("user")
@Api(tags = "用户模块")
public class UserMailController {

    @Autowired
    private IUserService iUserService;

    @ApiOperation(
            value = "获取绑定邮箱的验证码",
            notes = "用户输入邮箱，服务器会向用户发送一个确认绑定的验证码，以保证用户输入的邮箱是用户本人可用的邮箱",
            consumes = MediaType.APPLICATION_JSON_UTF8_VALUE,
            produces = MediaType.APPLICATION_JSON_UTF8_VALUE
    )
    @PostMapping("getBindEmailVerificationCode")
    public R getBindEmailVerificationCode(@Validated @RequestBody UserMailPo userMailPo) {
        boolean result = iUserService.getBindEmailVerificationCode(userMailPo);
        return R.data(result);
    }


    @ApiOperation(
            value = "为登录用户进行邮箱绑定",
            notes = "用户输入邮箱和获取到的验证码进行绑定",
            consumes = MediaType.APPLICATION_JSON_UTF8_VALUE,
            produces = MediaType.APPLICATION_JSON_UTF8_VALUE
    )
    @PostMapping("bindEmailToUser")
    public R bindEmailToUser(@Validated @RequestBody UserMailPo userMailPo) {
        boolean result = iUserService.bindEmailToUser(userMailPo);
        return R.data(result);
    }


    @ApiOperation(
            value = "通过绑定的邮箱获取登录验证码",
            notes = "用户输入邮箱，服务器会向用户发送一个登录使用的验证码，以保证用户输入的邮箱是用户本人绑定的邮箱",
            consumes = MediaType.APPLICATION_JSON_UTF8_VALUE,
            produces = MediaType.APPLICATION_JSON_UTF8_VALUE
    )
    @PostMapping("getLoginVerificationCodeByBindEmail")
    @LoginIgnore
    public R getLoginVerificationCodeByBindEmail(@Validated @RequestBody UserMailPo userMailPo) {
        boolean result = iUserService.getLoginVerificationCodeByEmail(userMailPo);
        return R.data(result);
    }


    @ApiOperation(
            value = "使用绑定邮箱进行登录",
            notes = "用户输入邮箱，服务器会向用户发送一个登录使用的验证码",
            consumes = MediaType.APPLICATION_JSON_UTF8_VALUE,
            produces = MediaType.APPLICATION_JSON_UTF8_VALUE
    )
    @PostMapping("loginByEmail")
    @LoginIgnore
    public R<LoginVo> loginByEmail(@Validated @RequestBody UserMailPo userMailPo) {
        LoginVo result = iUserService.loginByEmail(userMailPo);
        return R.data(result);
    }



}
