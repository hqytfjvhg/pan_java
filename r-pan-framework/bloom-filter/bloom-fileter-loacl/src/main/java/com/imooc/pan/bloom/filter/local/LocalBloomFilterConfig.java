package com.imooc.pan.bloom.filter.local;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * @author hqy
 * @create 2023/6/27
 */
@Component
@ConfigurationProperties(prefix = "com.imooc.pan.bloom.filter.local")
@Data
public class LocalBloomFilterConfig {

    /**
     * 允许在一个项目中有多个布隆过滤器
     */
    private List<LocalBloomFilterConfigItem> items;

}