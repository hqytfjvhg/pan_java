package com.imooc.pan.server.modules.user.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;

/**
 * @Author: LJM
 * @Date: 2024/1/22
 * @Description:
 **/
@Data
@ApiModel("用户登录成功返回的响应信息vo实体类")
public class LoginVo implements Serializable {

    private static final long serialVersionUID = -1394868731730641575L;

    private String token;

    @ApiModelProperty("是否已经绑定邮箱，前端可以根据这个字段在用户登录之后选择性的跳转到邮箱绑定页面")
    private boolean bindEmail;

    @ApiModelProperty("用户注册的密保问题")
    private String question;

}
