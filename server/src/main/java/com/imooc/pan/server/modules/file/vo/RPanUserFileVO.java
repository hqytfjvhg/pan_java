package com.imooc.pan.server.modules.file.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.imooc.pan.web.serializer.Date2StringSerializer;
import com.imooc.pan.web.serializer.IdEncryptSerializer;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 用户查询文件列表响应实体  vo是把数据返回给客户端 展示在浏览器上面的
 * @author hqy
 * @create 2023/6/15
 */
@Data
@ApiModel(value = "文件列表相应实体")
public class RPanUserFileVO implements Serializable {

    private static final long serialVersionUID = 6113069180217057240L;

    //id在返回给web端的时候,为了安全考虑,最好不要直接把id给返回  还有就是long的id可能会导致精度丢失,所以可以加上这个注解来避免这两种情况,会把id加密并且返回给前端的是一个字符串
    @JsonSerialize(using = IdEncryptSerializer.class)
    @ApiModelProperty(value = "文件ID")
    private Long fileId;

    @ApiModelProperty(value = "文件真实ID，后端用于接收数据使用的，不进行展示")
    private Long realFileId;

    @JsonSerialize(using = IdEncryptSerializer.class)
    @ApiModelProperty(value = "父文件夹ID")
    private Long parentId;

    @ApiModelProperty(value = "文件名称")
    private String filename;

    @ApiModelProperty(value = "文件大小描述")
    private String fileSizeDesc;

    @ApiModelProperty(value = "文件夹标识 0 否 1 是")
    private Integer folderFlag;

    @ApiModelProperty(value = "文件类型 1 普通文件 2 压缩文件 3 excel 4 word 5 pdf 6 txt 7 图片 8 音频 9 视频 10 ppt 11 源码文件 12 csv")
    private Integer fileType;

    @ApiModelProperty(value = "文件更新时间")
    @JsonSerialize(using = Date2StringSerializer.class)
    private Date updateTime;


    @ApiModelProperty(value = "视频封面截的第一帧，base64标识，前端对其进行图片解析，如果是视频文件类型并且这个字段是null或者是空，那么说明封面截取出现异常，需要前端单独给一个兜底显示")
    private String videoFirstFrameString;

    @ApiModelProperty(value = "视频封面Key")
    private String identifier;

}