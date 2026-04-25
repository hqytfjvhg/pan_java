package com.imooc.pan.server.modules.user.context;

import com.imooc.pan.server.modules.user.entity.RPanUser;
import lombok.Data;
import java.io.Serializable;

/**
 * 用户注册业务的上下实体对象
 * @author hqy
 * @create 2023/6/14
 */
@Data
public class UserRegisterContext implements Serializable{

    public static final long serialVersionUID = -4835860208501507531L;

    /**
     * 用户名
     */
    private String username;

    /**
     * 密码
     */
    private String password;

    /**
     * 密保问题
     */
    private String question;

    /**
     * 密保答案
     */
    private String answer;

    /**
     * 用户实体对象
     */
    private RPanUser entity;

}
