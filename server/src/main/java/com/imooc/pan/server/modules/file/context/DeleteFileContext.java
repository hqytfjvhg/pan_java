package com.imooc.pan.server.modules.file.context;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 批量删除文件上下文实体对象
 * @author hqy
 * @create 2023/6/16
 */
@Data
public class DeleteFileContext implements Serializable {

    private static final long serialVersionUID = -5040051387091567725L;

    /**
     * 要删除的文件ID集合  前端传过来的是string字符串 eg:id1,id2,id3构成的字符串
     */
    private List<Long> fileIdList;

    /**
     * 当前的登录用户ID
     */
    private Long userId;

}
