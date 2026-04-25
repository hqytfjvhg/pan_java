package com.imooc.pan.web.log;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.time.DateFormatUtils;

import java.util.Date;
import java.util.Map;

/**
 * http调用日志实体
 */
@NoArgsConstructor
@Getter
@Setter
@Accessors(chain = true)
@Slf4j
public class HttpLogEntity {

    /**
     * 请求时间
     */
    private String callTime;

    /**
     * 请求资源
     */
    private String requestUri;

    /**
     * 被调方法
     */
    private String method;

    /**
     * 调用者地址  解析到具体的城市
     */
    private String remoteAddr;

    /**
     * 调用的IP地址
     */
    private String ip;

    /**
     * 请求头
     */
    private Map<String, String> requestHeaders;

    /**
     * 请求参数
     */
    private String requestParams;

    /**
     * 响应状态
     */
    private Integer status;

    /**
     * 响应头
     */
    private Map<String, String> responseHeaders;

    /**
     * 响应数据
     */
    private String responseData;

    /**
     * 接口耗时
     */
    private String resolveTime;

    /**
     * 打印日志
     */
    public void print() {

        String uri = getRequestUri();
        String params = getRequestParams();
        if (uri.contains("/login")) {
            params = "敏感请求";
        }
        // 把日志信息合并成一条记录，好存入收集到es库中
        HttpLogEntity httpLogEntity = new HttpLogEntity();
        httpLogEntity.setCallTime(DateFormatUtils.ISO_8601_EXTENDED_DATETIME_FORMAT.format(new Date()));
        httpLogEntity.setRequestUri(uri);
        httpLogEntity.setMethod(getMethod());
        httpLogEntity.setRemoteAddr(getRemoteAddr());
        httpLogEntity.setIp(getIp());
        httpLogEntity.setRequestHeaders(getRequestHeaders());
        httpLogEntity.setRequestParams(params);
        httpLogEntity.setStatus(getStatus());
        httpLogEntity.setResponseHeaders(getResponseHeaders());
        httpLogEntity.setResponseData(getResponseData());
        httpLogEntity.setResolveTime(getResolveTime());
        log.info("requestInfo: {}",httpLogEntity);


        log.debug("====================HTTP CALL START====================");
        log.debug("callTime: {}", DateFormatUtils.ISO_8601_EXTENDED_DATETIME_FORMAT.format(new Date()));
        log.debug("requestUri: {}", uri);
        log.debug("method: {}", getMethod());
        log.debug("remoteAddr: {}", getRemoteAddr());
        log.debug("ip: {}", getIp());
        log.debug("requestHeaders: {}", getRequestHeaders());
        log.debug("requestParams: {}", params);
        log.debug("status: {}", getStatus());
        log.debug("responseHeaders: {}", getResponseHeaders());
        log.debug("responseData: {}", getResponseData());
        log.debug("resolveTime: {}", getResolveTime());
        log.debug("====================HTTP CALL FINISH====================");
    }

    @Override
    public String toString() {
        return "HttpLogEntity{" +
                "callTime='" + callTime + '\'' +
                ", requestUri='" + requestUri + '\'' +
                ", method='" + method + '\'' +
                ", remoteAddr='" + remoteAddr + '\'' +
                ", ip='" + ip + '\'' +
                ", requestHeaders=" + requestHeaders +
                ", requestParams='" + requestParams + '\'' +
                ", status=" + status +
                ", responseHeaders=" + responseHeaders +
                ", responseData='" + responseData + '\'' +
                ", resolveTime='" + resolveTime + '\'' +
                '}';
    }

    //    @Override
//    public String toString() {
//        StringBuilder stringBuilder = new StringBuilder();
//        stringBuilder.append("HTTP CALL START [");
//        stringBuilder.append("callTime: ");
//        stringBuilder.append(DateFormatUtils.ISO_8601_EXTENDED_DATETIME_FORMAT.format(new Date()));
//        stringBuilder.append(System.lineSeparator());
//
//        stringBuilder.append("requestUri: ");
//        stringBuilder.append(getRequestUri());
//        stringBuilder.append(System.lineSeparator());
//
//        stringBuilder.append("method: ");
//        stringBuilder.append(getMethod());
//        stringBuilder.append(System.lineSeparator());
//
//        stringBuilder.append("remoteAddr: ");
//        stringBuilder.append(getRemoteAddr());
//        stringBuilder.append(System.lineSeparator());
//
//        stringBuilder.append("ip: ");
//        stringBuilder.append(getIp());
//        stringBuilder.append(System.lineSeparator());
//
//        stringBuilder.append("requestHeaders: ");
//        stringBuilder.append(getRequestHeaders());
//        stringBuilder.append(System.lineSeparator());
//
////        stringBuilder.append("requestParams: ");
////        stringBuilder.append(getRequestParams());
////        stringBuilder.append(System.lineSeparator());
//
//        stringBuilder.append("status: ");
//        stringBuilder.append(getStatus());
//        stringBuilder.append(System.lineSeparator());
//
//        stringBuilder.append("responseHeaders: ");
//        stringBuilder.append(getResponseHeaders());
//        stringBuilder.append(System.lineSeparator());
//
//
//        stringBuilder.append("responseData: ");
//        stringBuilder.append(getResponseData());
//        stringBuilder.append(System.lineSeparator());
//
//
//        stringBuilder.append("resolveTime: ");
//        stringBuilder.append(getResolveTime());
//        stringBuilder.append(System.lineSeparator());
//
//        stringBuilder.append("] HTTP CALL FINISH");
//        return stringBuilder.toString();
//    }

}
