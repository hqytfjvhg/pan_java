package com.imooc.pan.server.common.cache;

import java.io.Serializable;

/**
 * 支持业务缓存的顶级service接口
 * @param <V>
 */
public interface CacheService<V>{

    /**
     * 根据ID查询实体
     * @param id  被序列化的id
     * @return V  泛型
     */
    V getById(Serializable id);


    /**
     * 根据ID来更新缓存信息
     * @param id
     * @param entity 更新的实体信息
     * @return
     */
    boolean updateById(Serializable id, V entity);

    /**
     * 根据ID来删除缓存信息
     * @param id
     * @return
     */
    boolean removeById(Serializable id);

}
