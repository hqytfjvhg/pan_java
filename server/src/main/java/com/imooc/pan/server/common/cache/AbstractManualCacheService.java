package com.imooc.pan.server.common.cache;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.google.common.collect.Lists;
import com.imooc.pan.cache.core.constants.CacheConstants;
import com.imooc.pan.core.exception.RPanBusinessException;
import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.collections.MapUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;

import java.io.Serializable;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 手动处理缓存的公用顶级父类
 * 如果一个类声明为实现了一个接口，但没有提供接口中所有方法的实现，那么该类必须被声明为抽象类
 * @param <V>
 */
public abstract class AbstractManualCacheService<V> implements ManualCacheService<V> {

    //required的默认值是true，表示spring在注入属性的时候，必须强制这个属性在容器中，否则容器启动就会报空指针异常，这里设置为false就不会在容器初始化话就要求你必须注入该属性
    @Autowired(required = false)
    private CacheManager cacheManager;

    //由于当前项目暂时是单实例项目，所以直接使用本地锁来解决这个缓存击穿的问题。 如果是分布式项目那么需要使用分布式锁
    private Object lock = new Object();

    //通过子类来进行实现  这里只是做一个定义
    protected abstract BaseMapper<V> getBaseMapper();

    /**
     * 根据ID查询实体
     * 1、查询缓存，如果命中，直接返回
     * 2、如果没有命中，查询数据库，这里的查库操作需要进行同步阻塞，否则如果此时出现大量针对该key的查询请求，很容易造成缓存击穿
     * 3、如果数据库有对应的记录，回填缓存
     *
     * @param id
     * @return V
     */
    @Override
    public V getById(Serializable id) {
        V result = getByCache(id);
        if (Objects.nonNull(result)){
            return result;
        }
        //synchronized的双重检查机制  解决单实例下的缓存击穿
        synchronized (lock){
            //必须在缓存中再查一遍，因为第一次进入同步代码块的线程后面会回填缓存，并发情况下阻塞进来的线程就可以直接从缓存中获取数据了
            result = getByCache(id);
            if (Objects.nonNull(result)){
                //查到了就直接缓存
                return result;
            }
            //没查到才去数据库中获取数据
            result = getByDB(id);
            if (Objects.nonNull(result)){
                //回填缓存
                putCache(id,result);
            }
        }
        return result;
    }


    /**
     * 更新数据库中的数据，删除缓存中的旧数据，后续需要缓存这个新数据，由查询去触发填充缓存
     * @param id
     * @param entity
     * @return 更新成功返回true 失败为false
     */
    @Override
    public boolean updateById(Serializable id, V entity) {
        int rowNum = getBaseMapper().updateById(entity);
        removeCache(id);
        return rowNum == 1;
    }


    /**
     * 根据ID来删除缓存信息
     * @param id
     * @return
     */
    @Override
    public boolean removeById(Serializable id) {
        int rowNum = getBaseMapper().deleteById(id);
        removeCache(id);
        return rowNum == 1;
    }

    /**
     * 根据ID集合查询缓存中的实体记录列表
     * @param ids
     * @return
     */
    @Override
    public List<V> getByIds(Collection<? extends Serializable> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            return Lists.newArrayList();
        }
        List<V> result = ids.stream().map(this::getById).collect(Collectors.toList());
        return result;
    }

    /**
     * 批量更新实体记录
     * @param entityMap
     * @return
     */
    @Override
    public boolean updateByIds(Map<? extends Serializable, V> entityMap) {
        if (MapUtils.isEmpty(entityMap)) {
            return false;
        }
        for (Map.Entry<? extends Serializable, V> entry : entityMap.entrySet()) {
            if (!updateById(entry.getKey(), entry.getValue())) {
                return false;
            }
        }
        return true;
    }

    /**
     * 批量删除实体记录
     * @param ids
     * @return
     */
    @Override
    public boolean removeByIds(Collection<? extends Serializable> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            return false;
        }
        for (Serializable id : ids) {
            if (!removeById(id)) {
                return false;
            }
        }
        return true;
    }


    /**
     * 获取缓存实体对象
     * @return
     */
    @Override
    public Cache getCache() {
        if (Objects.isNull(cacheManager)) {
            throw new RPanBusinessException("the cache manager is empty!");
        }
        return cacheManager.getCache(CacheConstants.R_PAN_CACHE_NAME);
    }


    /*******************************************************************/

    /**
     * 根据ID从缓存中查询对应的实体信息
     *
     * @param id
     * @return
     */
    private V getByCache(Serializable id) {
        String cacheKey = getCacheKey(id);
        Cache cache = getCache();
        if (Objects.isNull(cache)) {
            return null;
        }
        //包装器
        Cache.ValueWrapper valueWrapper = cache.get(cacheKey);
        if (Objects.isNull(valueWrapper)) {
            return null;
        }
        //获取包装对象中具体的值
        return (V) valueWrapper.get();
    }

    /**
     *生成对应的缓存key
     * @param id
     * @return
     */
    private  String getCacheKey(Serializable id){
        return String.format(getKeyFormat(), id);
    }

    /**
     * 根据主键去数据库查询对应的实体信息
     * @param id
     * @return
     */
    private V getByDB(Serializable id) {
        return getBaseMapper().selectById(id);
    }

    /**
     * 将实体信息保存到缓存中
     * @param id
     * @param entity
     */
    private void putCache(Serializable id, V entity) {
        //通过id生成对应的缓存key
        String cacheKey = getCacheKey(id);
        Cache cache = getCache();
        if (Objects.isNull(cache)) {
            return;
        }
        if (Objects.isNull(entity)) {
            return;
        }
        cache.put(cacheKey, entity);
    }

    /**
     * 删除缓存信息
     * @param id
     */
    private void removeCache(Serializable id) {
        String cacheKey = getCacheKey(id);
        Cache cache = getCache();
        if (Objects.isNull(cache)) {
            return;
        }
        cache.evict(cacheKey);
    }


}
