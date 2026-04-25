package com.imooc.pan.server.common.cache;

import org.springframework.cache.Cache;

import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 手动缓存处理的Service顶级接口
 * @param <V>
 */
public interface ManualCacheService<V> extends CacheService<V> {

    /**
     * 根据ID集合查询实体记录列表
     * Collection<? extends Serializable> ids：表示方法的参数，这里使用了泛型和通配符。
     * Collection 表示传入的是一个集合对象，<? extends Serializable> 表示集合中的元素必须是 Serializable 类型或其子类型的对象，即支持序列化。
     * ids 是参数的名称，可以根据实际情况命名
     * @param ids
     * @return
     */
    List<V> getByIds(Collection<? extends Serializable> ids);

    /**
     * 批量更新实体记录
     * @param entityMap
     * @return
     */
    boolean updateByIds(Map<? extends Serializable, V> entityMap);

    /**
     * 批量删除实体记录
     * @param ids
     * @return
     */
    boolean removeByIds(Collection<? extends Serializable> ids);

    /**
     * 获取缓存key的模版信息
     * @return
     */
    String getKeyFormat();

    /**
     * 获取缓存对象实体
     * @return
     */
    Cache getCache();


}
