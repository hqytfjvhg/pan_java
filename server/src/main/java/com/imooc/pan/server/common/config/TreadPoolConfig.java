package com.imooc.pan.server.common.config;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * 线程池的配置类
 */
@SpringBootConfiguration
public class TreadPoolConfig {

    @Bean(name = "eventListenerTaskExecutor")
    public ThreadPoolTaskExecutor eventListenerTaskExecutor() {
        ThreadPoolTaskExecutor taskExecutor = new ThreadPoolTaskExecutor();

        //根据自己服务器的配置来跳转这个数量
//        taskExecutor.setCorePoolSize(10);
//        taskExecutor.setMaxPoolSize(10);
//        taskExecutor.setKeepAliveSeconds(200);
//        taskExecutor.setQueueCapacity(2048);
        taskExecutor.setCorePoolSize(4);
        taskExecutor.setMaxPoolSize(6);
        taskExecutor.setKeepAliveSeconds(100);
        taskExecutor.setQueueCapacity(300);
        taskExecutor.setThreadNamePrefix("event-listener-thread");
        //拒绝策略：队列满了并且最大线程数全部在工作，那么再来提交任务，这个任务就交给提交任务的主线程去执行这个任务
        taskExecutor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());

        return taskExecutor;
    }
}
