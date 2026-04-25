package com.imooc.pan.server.modules.user.context;

import lombok.Data;

import java.io.Serializable;

/**
 * 重置用户密码的上下文对象
 * @author hqy
 * @create 2023/6/15
 */
@Data
public class ResetPasswordContext implements Serializable {

    private static final long serialVersionUID = 6483482439489859204L;

    /**
     * 用户名称
     */
    private String username;

    /**
     * 用户新密码
     */
    private String password;

    /**
     * 重置密码的临时token信息
     */
    private String token;

}
