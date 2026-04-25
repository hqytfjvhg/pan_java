package com.imooc.pan.storage.engine.fd;

import com.github.tobato.fastdfs.domain.StorePath;
import com.github.tobato.fastdfs.proto.storage.DownloadByteArray;
import com.github.tobato.fastdfs.service.FastFileStorageClient;
import com.imooc.pan.core.constants.RPanConstants;
import com.imooc.pan.core.exception.RPanFrameworkException;
import com.imooc.pan.core.utils.FileUtils;
import com.imooc.pan.storage.engine.core.AbstractStorageEngine;
import com.imooc.pan.storage.engine.core.context.*;
import com.imooc.pan.storage.engine.fd.config.FastDFSStorageEngineConfig;
import org.apache.commons.collections.CollectionUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

/**
 * FastDFS文件存储引擎的实现方案
 * @author hqy
 * @create 2023/6/16
 */
@Component
public class FastDFSStorageEngine extends AbstractStorageEngine {

    @Autowired
    private FastFileStorageClient client;

    @Autowired
    private FastDFSStorageEngineConfig config;


    /**
     * 执行保存物理文件的动作
     * @param context
     * @throws IOException
     */
    @Override
    protected void doStore(StoreFileContext context) throws IOException {
        //文件存储组名称  输入流对象  文件总大小
        StorePath storePath = client.uploadFile(config.getGroup(), context.getInputStream(), context.getTotalSize(), FileUtils.getFileExtName(context.getFilename()));
        context.setRealPath(storePath.getFullPath());
    }

    /**
     * 执行物理删除文件信息
     * @param context
     * @throws IOException
     */
    @Override
    protected void doDelete(DeleteFileContext context) throws IOException {
        List<String> realFilePathList = context.getRealFilePathList();
        if (CollectionUtils.isNotEmpty(realFilePathList)) {
            realFilePathList.stream().forEach(client::deleteFile);
        }
    }

    /**
     * 执行文件分片   fastDFS是不支持文件分片存储  只 支持文件的整体存储  所以如果使用fastDFS作为文件的底层存储系统的话是不支持文件分片上传的
     * @param context
     */
    @Override
    protected void doStoreChunk(StoreFileChunkContext context) {
        throw new RPanFrameworkException("FastDFS不支持分片上传的操作");
    }


    /**
     * 执行文件分片的动作
     * @param context
     * @throws IOException
     */
    @Override
    protected void doMergeFile(MergeFileContext context) throws IOException {
        throw new RPanFrameworkException("FastDFS不支持分片上传的操作");
    }

    /**
     * 读取文件内容并写入到输出流中
     * @param context
     * @throws IOException
     */
    @Override
    protected void doReadFile(ReadFileContext context) throws IOException {
        String realPath = context.getRealPath();
        //substring截取字符串 包头不包尾
        //因为我们在上传文件的时候是把文件分组到group组中的,所以获取文件的真实路径是需要
        String group = realPath.substring(RPanConstants.ZERO_INT, realPath.indexOf(RPanConstants.SLASH_STR));
        String path = realPath.substring(realPath.indexOf(RPanConstants.SLASH_STR) + RPanConstants.ONE_INT);

        DownloadByteArray downloadByteArray = new DownloadByteArray();
        byte[] bytes = client.downloadFile(group, path, downloadByteArray);

        OutputStream outputStream = context.getOutputStream();
        outputStream.write(bytes);
        outputStream.flush();
        outputStream.close();
    }


}
