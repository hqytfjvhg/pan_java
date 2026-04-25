package com.imooc.pan.server.common.mail;

import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * @Author: LJM
 * @Date: 2024/1/20
 * @Description: 邮件发送的配置信息
 **/
@Component
@Data
public class MailConfig {

    /**
     * 发送邮箱的用户邮箱名称
     */
    @Value("${spring.mail.username}")
    private String username;

    /**
     * 邮箱授权码
     */
    @Value("${spring.mail.password}")
    private String password;

    /**
     * 邮箱服务厂商域名
     */
    @Value("${spring.mail.host}")
    private String host;

}
