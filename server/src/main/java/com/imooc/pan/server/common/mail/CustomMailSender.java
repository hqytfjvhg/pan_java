package com.imooc.pan.server.common.mail;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import javax.mail.MessagingException;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeMessage;
import java.io.IOException;
import java.io.UnsupportedEncodingException;


/**
 * @Author: LJM
 * @Date: 2024/1/20
 * @Description: 邮件发送工具
 **/
@Component
@RequiredArgsConstructor
public class CustomMailSender {

    private final MailConfig mailConfig;

    @Autowired
    private JavaMailSender javaMailSender;


    /**
     * 发送文本邮件给指定邮箱
     * @param email    收件人邮箱
     * @param text  邮件内容信息
     * @param subject 邮件主题
     */
    public void sendEmail(String email,String text,String subject) throws MessagingException, UnsupportedEncodingException {
        MimeMessage mimeMessage = javaMailSender.createMimeMessage();
        MimeMessageHelper mimeMessageHelper = new MimeMessageHelper(mimeMessage);
        // 对发件人进行名称包装
        try {
            // 设置发件人
            mimeMessageHelper.setFrom(new InternetAddress(mailConfig.getUsername(), "云盘服务"));
            // 设置收件人
            mimeMessageHelper.setTo(email);
            mimeMessageHelper.setSubject(subject);
            // 使用 true 表示支持 HTML 格式的邮件内容
            mimeMessageHelper.setText(text, true);
        } catch (MessagingException | UnsupportedEncodingException e) {
           throw e;
        }

        javaMailSender.send(mimeMessage);
    }

}
