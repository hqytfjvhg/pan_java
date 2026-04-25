package com.imooc.pan.server.common.listenner.share;

import com.imooc.pan.server.common.event.file.DeleteFileEvent;
import com.imooc.pan.server.common.event.file.FileRestoreEvent;
import com.imooc.pan.server.modules.file.entity.RPanUserFile;
import com.imooc.pan.server.modules.file.enums.DelFlagEnum;
import com.imooc.pan.server.modules.file.service.IUserFileService;
import com.imooc.pan.server.modules.share.service.IShareService;
import org.apache.commons.collections.CollectionUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 监听文件状态变更（文件的删除与从回收站的还原）导致分享状态变更的处理器
 */
@Component
public class ShareStatusChangeListener {

    @Autowired
    private IUserFileService iUserFileService;

    @Autowired
    private IShareService iShareService;

    /**
     * 监听文件被删除之后，刷新所有受影响的分享的状态
     * @param event
     */
    @Async(value = "eventListenerTaskExecutor") //开启异步化，把任务交给配置的线程池去执行 value是线程池bean的name
    @EventListener(DeleteFileEvent.class)
    public void changeShare2FileDeleted(DeleteFileEvent event) {
        List<Long> fileIdList = event.getFileIdList();
        if (CollectionUtils.isEmpty(fileIdList)) {
            return;
        }
        //查询文件的所有子文件  这个查询结果有：被删除的文件，同时有被删除的文件列表下的所有子文件信息，并且这个子文件的状态我们也没考虑
        List<RPanUserFile> allRecords = iUserFileService.findAllFileRecordsByFileIdList(fileIdList);
        //对查询的结果进行过滤：没有被删除的文件(这里之所以获取的是没有删除的文件是因为在删除方法中删除文件夹的时候并没有对文件夹下的子文件进行删除标记)，然后收集文件的id
        List<Long> allAvailableFileIdList = allRecords.stream()
                .filter(record -> Objects.equals(record.getDelFlag(), DelFlagEnum.NO.getCode()))
                .map(RPanUserFile::getFileId)
                .collect(Collectors.toList());
        //在事件监听之前文件已经被删除  所以这个fileIdList是不在这个allAvailableFileIdList中的
        //之所以要把fileIdList加进来是因为我们这里做的是文件的分享状态的修改（根本原因是，查询分享详情的时候没有做使用文件的删除标识来做过滤条件）  我们更加需要对删除的文件进行分享的状态的修改
        allAvailableFileIdList.addAll(fileIdList);
        // todo 断点执行到这里就看不见了 后面部署成功后结合数据库的数据变化看看？？
        iShareService.refreshShareStatus(allAvailableFileIdList);
    }

    /**
     * 监听文件被还原后，刷新所有受影响的分享的状态
     * @param event
     */
    @Async(value = "eventListenerTaskExecutor")
    @EventListener(FileRestoreEvent.class)
    public void changeShare2Normal(FileRestoreEvent event) {
        //fileIdList是还原的文件列表
        List<Long> fileIdList = event.getFileIdList();
        if (CollectionUtils.isEmpty(fileIdList)) {
            return;
        }
        //查询fileId下的所有子文件  递归
        List<RPanUserFile> allRecords = iUserFileService.findAllFileRecordsByFileIdList(fileIdList);
        //把已经被删除的子文件给过滤出去  已经被删除的文件不需要再展示到这个分享链接的中
        List<Long> allAvailableFileIdList = allRecords.stream()
                .filter(record -> Objects.equals(record.getDelFlag(), DelFlagEnum.NO.getCode()))
                .map(RPanUserFile::getFileId)
                .collect(Collectors.toList());
        //这个必须要加 否则会导致查询的结果allRecords中不包含这个删除后的文件fileIdList  就会导致下游刷新文件状态的时候，这个allAvailableFileIdList这个集合为空
        //因为是异步执行的，会出现：恢复文件的方法的代码逻辑一执行完然后就被这个监听器进行了消费，但是此时恢复的操作的事务可能还没提交（文件删除状态没修改），就导致了我们去数据库中查询出来的数据不包含这个恢复的文件id（fileIdList），从而导致下游的SQL查询空指针
        allAvailableFileIdList.addAll(fileIdList);
        iShareService.refreshShareStatus(allAvailableFileIdList);
    }

}
