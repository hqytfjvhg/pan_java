package com.imooc.pan.server.common.utils;

import java.util.Random;

/**
 * @Author: LJM
 * @Date: 2024/1/20
 * @Description:
 **/
public class VerificationCodeGeneratorUtil {


    /**
     * 生成指定位数的验证码，如果传入的位数是null或者是0，那么默认生成6位数的验证码
     * @param codeLength  验证码的位数
     * @return 生成的验证码
     */
    public static String generateVerificationCode(Integer codeLength) {

        if (codeLength == null || codeLength == 0){
            // 设置验证码位数
            codeLength = 6;
        }

        // 可选的验证码字符
        String characters = "0123456789";

        // 用于生成随机数的 Random 对象
        Random random = new Random();

        // 用于存储生成的验证码
        StringBuilder verificationCode = new StringBuilder();

        // 循环生成验证码
        for (int i = 0; i < codeLength; i++) {
            // 从字符集中随机选择一个字符
            char randomChar = characters.charAt(random.nextInt(characters.length()));
            // 将字符添加到验证码
            verificationCode.append(randomChar);
        }

        // 返回生成的验证码
        return verificationCode.toString();
    }

}
