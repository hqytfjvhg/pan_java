package com.imooc.pan.server.modules.user.service.cache;

import com.imooc.pan.cache.core.constants.CacheConstants;
import com.imooc.pan.server.common.cache.AnnotationCacheService;
import com.imooc.pan.server.modules.user.entity.RPanUser;
import com.imooc.pan.server.modules.user.mapper.RPanUserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import java.io.Serializable;

/**
 * 用户模块缓存业务处理类
 */
@Component(value = "userAnnotationCacheService")
public class UserCacheService implements AnnotationCacheService<RPanUser> {

    @Autowired
    private RPanUserMapper mapper;

    /**
     * 根据ID查询实体
     * keyGenerator 是缓存的key  有一个默认的，如果不想使用默认的话，那么就把keyGenerator的值写成你要自己生成key的这个bean的name
     * sync = true  表示使用加本地锁的方式来规避缓存击穿  相当于我们手动实现synchronized锁的双重检查一样的效果
     * @param id
     * @return
     */
    @Cacheable(cacheNames = CacheConstants.R_PAN_CACHE_NAME, keyGenerator = "userIdKeyGenerator", sync = true)
    @Override
    public RPanUser getById(Serializable id) {
        RPanUser rPanUser = mapper.selectById(id);
        return rPanUser;
        //return mapper.selectById(id);
    }

    /**
     * 更新数据库中的数据，删除缓存中的旧数据，后续需要缓存这个变更后的新数据，由查询去触发填充缓存
     * 【更新成功，才会触发缓存清除操作】
     * @param id
     * @param entity
     * @return
     */
    @CacheEvict(cacheNames = CacheConstants.R_PAN_CACHE_NAME, keyGenerator = "userIdKeyGenerator")
    @Override
    public boolean updateById(Serializable id, RPanUser entity) {
        return mapper.updateById(entity) == 1;
    }

    /**
     * 根据ID来删除缓存信息
     *
     * @param id
     * @return
     */
    @CacheEvict(cacheNames = CacheConstants.R_PAN_CACHE_NAME, keyGenerator = "userIdKeyGenerator")
    @Override
    public boolean removeById(Serializable id) {
        return mapper.deleteById(id) == 1;
    }

}
