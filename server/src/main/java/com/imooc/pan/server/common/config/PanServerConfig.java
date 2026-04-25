package com.imooc.pan.server.common.config;

import com.imooc.pan.core.constants.RPanConstants;
import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;

@Component
@ConfigurationProperties(prefix = "com.imooc.pan.server")
@Data
public class PanServerConfig {

    @Value("${com.imooc.pan.server.share-prefix}")
    private String sharePrefix;

    /**
     * 文件分片的过期天数
     */
    private Integer chunkFileExpirationDays = RPanConstants.ONE_INT;

    /**
     * 分享链接的前缀
     */
//    private String sharePrefix;

//    /**
//     * 初试化分享链接前缀
//     * 在 Bean 初始化后执行该方法
//     */
//    @PostConstruct
//    public void init() {
//        this.sharePrefix = "http://127.0.0.1:" + serverPort + "/share/";
//    }

    //如果直接像下面这样进行字符串的拼接会导致这个serverPort为null
    //在类的成员变量初始化时，serverPort 的初始值是 "http://127.0.0.1:" + serverPort + "/share/"，这时无法获取到实际的 serverPort 值，导致 serverPort 为 null。
    //这是因为在类成员变量初始化阶段，还没有进行属性注入，所以无法获取到属性值。因此，将属性值与其他字符串拼接的操作无法成功。
    // private String sharePrefix = "http://127.0.0.1:" + serverPort + "/share/";

}
