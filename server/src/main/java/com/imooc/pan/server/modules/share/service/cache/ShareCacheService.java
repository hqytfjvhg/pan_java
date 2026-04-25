package com.imooc.pan.server.modules.share.service.cache;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.imooc.pan.server.common.cache.AbstractManualCacheService;
import com.imooc.pan.server.modules.share.entity.RPanShare;
import com.imooc.pan.server.modules.share.mapper.RPanShareMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 手动缓存实现分享业务的查询等操作
 * @author hqy
 * @create 2023/6/26
 */
@Component(value = "shareManualCacheService")
public class ShareCacheService extends AbstractManualCacheService<RPanShare> {


    @Autowired
    private RPanShareMapper mapper;

    @Override
    protected BaseMapper<RPanShare> getBaseMapper() {
        return mapper;
    }

    /**
     * 获取缓存key的模版信息
     * %s 是一个占位符，表示在实际使用时会被替换为具体的值，例：id为12345，那么返回的值为 SHARE:ID:12345
     * @return
     */
    @Override
    public String getKeyFormat() {
        return "SHARE:ID:%s";
    }
}
