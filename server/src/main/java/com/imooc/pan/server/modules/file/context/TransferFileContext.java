package com.imooc.pan.server.modules.file.context;

import com.imooc.pan.server.modules.file.entity.RPanUserFile;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 文件转移操作上下文实体对象
 * @author hqy
 * @create 2023/6/20
 */
@Data
public class TransferFileContext implements Serializable {

    private static final long serialVersionUID = 8275733772636224847L;

    /**
     * 要转移的文件ID集合 解密之后的
     */
    private List<Long> fileIdList;

    /**
     * 目标文件夹ID  解密之后的
     */
    private Long targetParentId;

    /**
     * 当前登录的用户ID
     */
    private Long userId;

    /**
     * 要转移的文件列表  在进行校验的时候就可以直接把值保存到这里来让执行转移文件的方法使用
     */
    private List<RPanUserFile> prepareRecords;

}
