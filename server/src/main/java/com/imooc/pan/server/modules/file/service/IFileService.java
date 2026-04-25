package com.imooc.pan.server.modules.file.service;

import com.imooc.pan.server.modules.file.context.FileChunkMergeAndSaveContext;
import com.imooc.pan.server.modules.file.context.FileSaveContext;
import com.imooc.pan.server.modules.file.entity.RPanFile;
import com.baomidou.mybatisplus.extension.service.IService;

/**
* @author hqy
* @description 针对表【r_pan_file(物理文件信息表)】的数据库操作Service
* @createDate 2024-02-14 10:19:29
*/
public interface IFileService extends IService<RPanFile> {


    /**
     * 上传单文件并保存实体记录
     * @param context
     */
    void saveFile(FileSaveContext context);

    /**
     * 合并物理文件并保存物理文件记录
     * @param fileChunkMergeAndSaveContext
     */
    void mergeFileChunkAndSaveFile(FileChunkMergeAndSaveContext fileChunkMergeAndSaveContext);

}
