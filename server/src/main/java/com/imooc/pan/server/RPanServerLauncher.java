package com.imooc.pan.server;

import com.imooc.pan.core.constants.RPanConstants;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.ansi.AnsiColor;
import org.springframework.boot.ansi.AnsiOutput;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.servlet.ServletComponentScan;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import java.net.InetAddress;


/**
 * @author hqy
 * @create 2023/6/13
 */
@SpringBootApplication(scanBasePackages = RPanConstants.BASE_COMPONENT_SCAN_PATH)
@ServletComponentScan(basePackages = RPanConstants.BASE_COMPONENT_SCAN_PATH)
@EnableTransactionManagement
@MapperScan(basePackages = RPanConstants.BASE_COMPONENT_SCAN_PATH+".server.modules.**.mapper")
@EnableAsync //开启异步化
@Slf4j
//@EnableBinding(PanChannels.class)
public class RPanServerLauncher {
    public static void main(String[] args) {
        ConfigurableApplicationContext applicationContext = SpringApplication.run(RPanServerLauncher.class);
        printStartLog(applicationContext);
    }

    /**
     * 打印启动日志
     * @param applicationContext
     */
    private static void printStartLog(ConfigurableApplicationContext applicationContext) {
        String address = getHostAddress();
        String serverPort = applicationContext.getEnvironment().getProperty("server.port");
        //String contextPath = applicationContext.getEnvironment().getProperty("server.servlet.context-path");
        String serverUrl = null;
        if (StringUtils.isEmpty(address)) {
            serverUrl = String.format("http://%s:%s", "127.0.0.1", serverPort);
        }else {
            serverUrl = String.format("http://%s:%s",address, serverPort);
        }
        log.info(AnsiOutput.toString(AnsiColor.BRIGHT_BLUE, "r pan server started at: ", serverUrl));
        if (checkShowServerDoc(applicationContext)) {
            log.info(AnsiOutput.toString(AnsiColor.BRIGHT_BLUE, "r pan server's doc started at:", serverUrl + "/doc.html"));
        }
        log.info(AnsiOutput.toString(AnsiColor.BRIGHT_YELLOW, "r pan server has started successfully!"));
    }

    /**
     * 校验是否开启了接口文档
     *
     * @param applicationContext
     * @return
     */
    private static boolean checkShowServerDoc(ConfigurableApplicationContext applicationContext) {
        return applicationContext.getEnvironment().getProperty("swagger2.show", Boolean.class, true) && applicationContext.containsBean("swagger2Config");
    }


    /**
     * 获取服务器ip地址
     * @return
     */
    private static String getHostAddress() {
        try {
            InetAddress address = InetAddress.getLocalHost();
            return address.getHostAddress();
        } catch (Exception e) {
            e.printStackTrace();
            return "127.0.0.1";
        }
    }
}
