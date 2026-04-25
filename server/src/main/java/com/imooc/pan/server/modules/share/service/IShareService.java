package com.imooc.pan.server.modules.share.service;

import com.imooc.pan.server.modules.file.vo.RPanUserFileVO;
import com.imooc.pan.server.modules.share.context.*;
import com.imooc.pan.server.modules.share.entity.RPanShare;
import com.baomidou.mybatisplus.extension.service.IService;
import com.imooc.pan.server.modules.share.vo.RPanShareUrlListVO;
import com.imooc.pan.server.modules.share.vo.RPanShareUrlVO;
import com.imooc.pan.server.modules.share.vo.ShareDetailVO;
import com.imooc.pan.server.modules.share.vo.ShareSimpleDetailVO;

import java.util.List;

/**
* @author hqy
* @description 针对表【r_pan_share(用户分享表)】的数据库操作Service
* @createDate 2024-02-14 10:23:46
*/
public interface IShareService extends IService<RPanShare> {

    /**
     * 创建文件分享链接
     * @param context
     * @return
     */
    RPanShareUrlVO create(CreateShareUrlContext context);

    /**
     * 查询我的分享列表
     * @param context
     * @return
     */
    List<RPanShareUrlListVO> getShares(QueryShareListContext context);

    /**
     * 取消分享
     * @param context
     */
    void cancelShare(CancelShareContext context);

    /**
     * 校验分享码
     * @param context
     * @return
     */
    String checkShareCode(CheckShareCodeContext context);

    /**
     * 查询分享的详情
     * @param context
     * @return
     */
    ShareDetailVO detail(QueryShareDetailContext context);

    /**
     * 查询分享的简单详情
     * @param context
     * @return
     */
    ShareSimpleDetailVO simpleDetail(QueryShareSimpleDetailContext context);

    /**
     * 获取下一级的文件列表
     * @param context
     * @return
     */
    List<RPanUserFileVO> fileList(QueryChildFileListContext context);

    /**
     * 转存至我的网盘
     * @param context
     */
    void saveFiles(ShareSaveContext context);

    /**
     * 分享文件的下载
     * @param context
     */
    void download(ShareFileDownloadContext context);

    /**
     * 刷新受影响的文件的对应的分享状态
     * @param allAvailableFileIdList
     */
    void refreshShareStatus(List<Long> allAvailableFileIdList);

    /**
     *滚动查询以及分享的Id
     * @param startId
     * @param limit
     * @return
     */
    List<Long> rollingQueryShareId(long startId, long limit);
}
