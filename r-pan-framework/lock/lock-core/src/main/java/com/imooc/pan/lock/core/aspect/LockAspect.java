package com.imooc.pan.lock.core.aspect;

import com.imooc.pan.core.exception.RPanFrameworkException;
import com.imooc.pan.lock.core.LockContext;
import com.imooc.pan.lock.core.key.KeyGenerator;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.integration.support.locks.LockRegistry;
import org.springframework.stereotype.Component;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Lock;

/**
 * 框架分布式锁统一切面增强逻辑实现
 */
@Component
@Aspect
@Slf4j
public class LockAspect implements ApplicationContextAware {

    private ApplicationContext applicationContext;

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) {
        this.applicationContext = applicationContext;
    }

    //这个是实现锁的获取方法的关键 用什么方法实现就注入什么的registry
    @Autowired
    private LockRegistry lockRegistry;

    /**
     * 自定义注解的切面
     */
    @Pointcut(value = "@annotation(com.imooc.pan.lock.core.annotation.Lock)")
    public void lockPointcut() {

    }

    @Around("lockPointcut()")
    public Object aroundLock(ProceedingJoinPoint proceedingJoinPoint) {

        Object result = null;
        LockContext lockContext = LockContext.init(proceedingJoinPoint);
        //通过锁的上下文实体信息来获取锁 获取锁的逻辑是基于spring中的integration的锁注册方法来获取的
        Lock lock = checkAndGetLock(lockContext);

        if (Objects.isNull(lock)) {
            log.error("lock aspect get lock fail.");
            throw new RPanFrameworkException("aroundLock get lock fail");
        }

        boolean lockResult = false;

        try {
            //尝试获取锁  指定时间内获取  第一个参数是过期时间  第二个参数是时间的单位  避免死锁的情况出现
            lockResult = lock.tryLock(lockContext.getAnnotation().expireSecond(), TimeUnit.SECONDS);
            //获取成功，那么就执行切点的原方法
            if (lockResult) {
                Object[] args = proceedingJoinPoint.getArgs();
                //可能是提前知道了这个锁的业务  知道了会被加在哪些方法上面
                //调用切点的原方法  执行完成后释放锁  为什么这里需要传参数了？？？ 之前写的两个切面加强类都是没用用到args参数
                //System.out.println("Lock切面中接收到的参数为：" +  Arrays.stream(args).collect(Collectors.toList()););
                result = proceedingJoinPoint.proceed(args);
            }
        } catch (InterruptedException e) {
            log.error("lock aspect tryLock exception.", e);
            throw new RPanFrameworkException("aroundLock tryLock fail.");
        } catch (Throwable e) {
            log.error("lock aspect tryLock exception.", e);
            throw new RPanFrameworkException("aroundLock tryLock fail.");
        } finally {
            //记得释放锁
            if (lockResult) {
                //删除 Redis 中对应的键值对，释放锁
                lock.unlock();
            }
        }

        return result;
    }

    /**
     * 检查上下文的配置信息，返回锁实体
     *
     * @param lockContext
     * @return
     */
    private Lock checkAndGetLock(LockContext lockContext) {
        if (Objects.isNull(lockRegistry)) {
            log.error("the lockRegistry is not found...");
            return null;
        }
        //这个key是用来标识这个锁的，key会被存入Redis中
        String lockKey = getLockKey(lockContext);
        if (StringUtils.isBlank(lockKey)) {
            return null;
        }
        //获取锁的逻辑是基于spring中的integration的锁注册方法来获取的
        Lock lock = lockRegistry.obtain(lockKey);
        return lock;
    }

    /**
     * 获取锁key的私有方法
     *
     * @param lockContext
     * @return
     */
    private String getLockKey(LockContext lockContext) {
        KeyGenerator keyGenerator = applicationContext.getBean(lockContext.getAnnotation().keyGenerator());
        if (Objects.nonNull(keyGenerator)) {
            return keyGenerator.generateKey(lockContext);
        }
        log.error("the keyGenerator is not found...");
        return StringUtils.EMPTY;
    }


}
