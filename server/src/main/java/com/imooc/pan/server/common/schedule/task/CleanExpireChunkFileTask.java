package com.imooc.pan.server.common.schedule.task;

import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.imooc.pan.core.constants.RPanConstants;
import com.imooc.pan.schedule.ScheduleTask;
import com.imooc.pan.server.common.event.log.ErrorLogEvent;
import com.imooc.pan.server.modules.file.entity.RPanFileChunk;
import com.imooc.pan.server.modules.file.service.IFileChunkService;
import com.imooc.pan.storage.engine.core.StorageEngine;
import com.imooc.pan.storage.engine.core.context.DeleteFileContext;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.CollectionUtils;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 过期分片的清理任务
 */
@Component
@Slf4j
public class CleanExpireChunkFileTask implements ScheduleTask, ApplicationContextAware {

    //批量查询的数量
    private static final Long BATCH_SIZE = 500L;

    @Autowired
    private IFileChunkService iFileChunkService;

    @Autowired
    private StorageEngine storageEngine;

    private ApplicationContext applicationContext;

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        this.applicationContext = applicationContext;
    }

    /**
     * 获取定时任务的名称
     * @return
     */
    @Override
    public String getName() {
        return "CleanExpireChunkFileTask";
    }

    /**
     * 执行清理任务
     * 1、滚动查询过期的文件分片
     * 2、删除物理文件（委托存储引擎去实现）
     * 3、删除过期分片的记录信息
     * 4、重置上次查询的最大文件分片记录id，继续滚动查询
     *
     * 批量的定时任务必须滚动执行 因为这个可能涉及到全表的扫描  如果一致扫描的话会消耗大量的系统资源  比如说使用线程池
     */
    @Override
    public void run() {
        log.info("{} start clean expire chunk file...", getName());

        //存放过期分片的列表
        List<RPanFileChunk> expireFileChunkRecords;
        //滚动指针的大小
        Long scrollPointer = 1L;

        //只要这个过期分片列表中不为空,那就一直执行清理操作
        do {
            expireFileChunkRecords = scrollQueryExpireFileChunkRecords(scrollPointer);
            if (CollectionUtils.isNotEmpty(expireFileChunkRecords)) {
                deleteRealChunkFiles(expireFileChunkRecords);
                List<Long> idList = deleteChunkFileRecords(expireFileChunkRecords);
                //重置滚动指针
                scrollPointer = Collections.max(idList);
            }
        } while (CollectionUtils.isNotEmpty(expireFileChunkRecords));

        log.info("{} finish clean expire chunk file...", getName());

    }

    /**
     * 删除过期文件分片记录
     * @param expireFileChunkRecords
     * @return 即将删除的文件记录id的集合
     */
    private List<Long> deleteChunkFileRecords(List<RPanFileChunk> expireFileChunkRecords) {
        List<Long> idList = expireFileChunkRecords.stream().map(RPanFileChunk::getId).collect(Collectors.toList());
        iFileChunkService.removeByIds(idList);
        return idList;
    }

    /**
     * 物理删除过期的文件分片文件实体
     * @param expireFileChunkRecords
     */
    private void deleteRealChunkFiles(List<RPanFileChunk> expireFileChunkRecords) {
        DeleteFileContext deleteFileContext = new DeleteFileContext();
        List<String> realPaths = expireFileChunkRecords.stream().map(RPanFileChunk::getRealPath).collect(Collectors.toList());
        deleteFileContext.setRealFilePathList(realPaths);
        try {
            storageEngine.delete(deleteFileContext);
        } catch (IOException e) {
            saveErrorLog(realPaths);
        }
    }

    /**
     * 滚动查询过期的文件分片记录
     * @param scrollPointer
     * @return
     */
    private List<RPanFileChunk> scrollQueryExpireFileChunkRecords(Long scrollPointer) {
        QueryWrapper queryWrapper = Wrappers.query();
        //过期时间小于等于当前时间
        queryWrapper.le("expiration_time", new Date());
        //id需要大于等于滚动指针(表中的记录数量条数要大于等于滚动指针)  文件分片记录表中的id是从0开始的
        queryWrapper.ge("id", scrollPointer);
        //批量查询
        queryWrapper.last(" limit " + BATCH_SIZE);
        return iFileChunkService.list(queryWrapper);
    }

    /**
     * @param realPaths
     */
    private void saveErrorLog(List<String> realPaths) {
        ErrorLogEvent event = new ErrorLogEvent(this,"文件物理删除失败，请手动执行文件删除！文件路径为：" + JSON.toJSONString(realPaths), RPanConstants.ZERO_LONG);
        applicationContext.publishEvent(event);
    }

}
