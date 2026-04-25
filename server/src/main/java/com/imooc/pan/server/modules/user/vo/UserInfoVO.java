package com.imooc.pan.server.modules.user.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.imooc.pan.web.serializer.IdEncryptSerializer;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;

/**
 * @author hqy
 * @create 2023/6/15
 */
@ApiModel(value = "用户基本信息实体")
@Data
public class UserInfoVO implements Serializable {

    private static final long serialVersionUID = 831556981609248699L;

    @ApiModelProperty("用户名称")
    private String username;

    @ApiModelProperty("用户根目录的加密ID")
    @JsonSerialize(using = IdEncryptSerializer.class)  //如果直接使用long类型的id会导致精度丢失的问题,所以对其进行序列化并且进行加密
    private Long rootFileId;

    @ApiModelProperty("用户根目录名称")
    private String rootFilename;

}
