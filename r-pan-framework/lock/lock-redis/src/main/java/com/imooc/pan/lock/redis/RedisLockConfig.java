package com.imooc.pan.lock.redis;

import com.imooc.pan.lock.core.LockConstants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.integration.redis.util.RedisLockRegistry;
import org.springframework.integration.support.locks.LockRegistry;

/**
 * 基于Redis使用分布式锁
 * 该方案集成spring-data-redis，配置项也复用原来的配置，不重复造轮子
 */
@SpringBootConfiguration
@Slf4j
public class RedisLockConfig {


    /**
     * RedisLockRegistry 实现分布式锁的基本原理：
     * 1. 获取锁：当一个线程想要获取锁时，它会向 Redis 中写入一个特定的键值对作为锁的标识，
     * 同时设置一个过期时间。如果写入成功，说明该线程成功获取到了锁；如果写入失败，
     * 说明锁已经被其他线程占用，当前线程需要等待。
     * 2. 释放锁：当一个线程完成任务后，它会删除 Redis 中对应的键值对，释放锁。
     * 这样其他线程就可以再次尝试获取锁。
     * 3. 锁的有效性：为了保证锁的有效性，通常会为锁设置一个合理的过期时间。
     * 如果持有锁的线程在执行任务时发生异常或者超时，无法及时释放锁，那么锁将在过期时间后自动释放，
     * 以避免出现死锁的情况。
     * @param redisConnectionFactory
     * @return
     */
    @Bean
    public LockRegistry redisLockRegistry(RedisConnectionFactory redisConnectionFactory) {
        RedisLockRegistry lockRegistry = new RedisLockRegistry(redisConnectionFactory, LockConstants.R_PAN_LOCK);
        log.info("redis lock is loaded successfully!");
        return lockRegistry;
    }

}
