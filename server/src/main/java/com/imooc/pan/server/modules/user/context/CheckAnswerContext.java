package com.imooc.pan.server.modules.user.context;

import lombok.Data;

import java.io.Serializable;

/**
 * 校验密保答案上下文对象
 * @author hqy
 * @create 2023/6/15
 */
@Data
public class CheckAnswerContext implements Serializable {

    private static final long serialVersionUID = -947015711857341702L;

    /**
     * 用户名称
     */
    private String username;

    /**
     * 密保问题
     */
    private String question;

    /**
     * 密保答案
     */
    private String answer;

}
