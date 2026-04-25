package com.imooc.pan.swagger2;

import com.imooc.pan.core.constants.RPanConstants;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * swagger2配置属性实体
 */
@Data
@Component
@ConfigurationProperties(prefix = "swagger2")
public class Swagger2ConfigProperties {

    //控制swagger文件是否要进行展示
    private boolean show = true;

    private String groupName = "r-pan";

    private String basePackage = RPanConstants.BASE_COMPONENT_SCAN_PATH;

    private String title = "r-pan-server";

    private String description = "r-pan-server";

    private String termsOfServiceUrl = "http://127.0.0.1:${server.port}";

    //联系人
    private String contactName = "LJM";

    private String contactUrl = "https://blog.csdn.net/weixin_53142722";

    private String contactEmail = "1657544279@qq.com";

    private String version = "1.0";

}
