package com.imooc.pan.lock.local.instance;

import com.imooc.pan.lock.core.annotation.Lock;
import org.springframework.stereotype.Component;

/**
 * lock实测实例
 */
@Component
public class LockTester {

    //#name key的生成策略支持el表达式
    @Lock(name = "testLock", keys = "#name", expireSecond = 10L)
    public String testLock(String name) {
        System.out.println(Thread.currentThread().getName() + " get the lock.");
        String result = "hello " + name;
        System.out.println(Thread.currentThread().getName() + " release the lock.");
        return result;
    }

}
