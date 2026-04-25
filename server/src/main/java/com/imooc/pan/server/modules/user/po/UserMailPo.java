package com.imooc.pan.server.modules.user.po;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.Email;
import javax.validation.constraints.NotBlank;
import java.io.Serializable;

/**
 * @Author: LJM
 * @Date: 2024/1/20
 * @Description:
 **/
@Data
@ApiModel(value = "用户使用邮箱业务入参实体类")
public class UserMailPo implements Serializable {


    private static final long serialVersionUID = 1941034616349652377L;

    @ApiModelProperty(value = "用户邮箱", required = true)
    @NotBlank(message = "邮箱不能为空")
    @Email(message = "邮箱格式不正确")
    private String email;


    @ApiModelProperty(value = "验证码，进行绑定的时候使用", required = false)
    private String code;



}
