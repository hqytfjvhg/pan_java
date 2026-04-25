package com.imooc.pan.server.modules.file.context;

import lombok.Data;

import javax.servlet.http.HttpServletResponse;
import java.io.Serializable;

/**
 * 文件预览上下文实体
 * @author hqy
 * @create 2023/6/20
 */
@Data
public class FilePreviewContext implements Serializable {

    private static final long serialVersionUID = 4017444860148856342L;

    /**
     * 文件ID
     */
    private Long fileId;

    /**
     * 请求响应对象
     */
    private HttpServletResponse response;

    /**
     * 当前登录的用户ID
     */
    private Long userId;

}