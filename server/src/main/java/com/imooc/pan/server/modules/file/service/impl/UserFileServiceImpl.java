package com.imooc.pan.server.modules.file.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.google.common.collect.Lists;
import com.imooc.pan.core.constants.RPanConstants;
import com.imooc.pan.core.exception.RPanBusinessException;
import com.imooc.pan.core.utils.FileUtils;
import com.imooc.pan.core.utils.IdUtil;
import com.imooc.pan.server.common.event.file.DeleteFileEvent;
import com.imooc.pan.server.common.event.search.UserSearchEvent;
import com.imooc.pan.server.common.utils.HttpUtil;
import com.imooc.pan.server.common.utils.UserIdUtil;
import com.imooc.pan.server.common.utils.VideoUtil;
import com.imooc.pan.server.modules.file.constants.FileConstants;
import com.imooc.pan.server.modules.file.context.*;
import com.imooc.pan.server.modules.file.converter.FileConverter;
import com.imooc.pan.server.modules.file.entity.RPanFile;
import com.imooc.pan.server.modules.file.entity.RPanUserFile;
import com.imooc.pan.server.modules.file.enums.DelFlagEnum;
import com.imooc.pan.server.modules.file.enums.FileTypeEnum;
import com.imooc.pan.server.modules.file.enums.FolderFlagEnum;
import com.imooc.pan.server.modules.file.mapper.RPanFileMapper;
import com.imooc.pan.server.modules.file.service.IFileChunkService;
import com.imooc.pan.server.modules.file.service.IFileService;
import com.imooc.pan.server.modules.file.service.IUserFileService;
import com.imooc.pan.server.modules.file.mapper.RPanUserFileMapper;
import com.imooc.pan.server.modules.file.vo.*;
import com.imooc.pan.storage.engine.core.StorageEngine;
import com.imooc.pan.storage.engine.core.context.ReadFileContext;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Collectors;

/**
* @author hqy
* @description 针对表【r_pan_user_file(用户文件信息表)】的数据库操作Service实现
* @createDate 2024-02-14 10:19:29
*/
@Service(value = "userFileService")
@Slf4j
public class UserFileServiceImpl extends ServiceImpl<RPanUserFileMapper, RPanUserFile>
    implements IUserFileService, ApplicationContextAware {

    private ApplicationContext applicationContext;


    @Override
    public void setApplicationContext(ApplicationContext applicationContext) {
            this.applicationContext = applicationContext;
    }

    @Autowired
    private IFileService iFileService;

    @Autowired
    private FileConverter fileConverter;

    @Autowired
    private IFileChunkService iFileChunkService;

    @Autowired
    private StorageEngine storageEngine;

    @Autowired
    private IUserFileService iUserFileService;

    @Autowired
    private RPanUserFileMapper rPanUserFileMapper;

    @Autowired
    private RPanFileMapper rPanFileMapper;

    @Autowired
    private RedisTemplate<String,Object> redisTemplate;


    /**
     * 创建文件夹信息
     * 思考:创建的文件夹后续可能会对其进行文件的插入、删除操作，所以我们需要先把一些共有操作的方法抽离出来，方便复用
     * @param createFolderContext
     * @return
     */
    @Override
    public Long createFolder(CreateFolderContext createFolderContext) {
        return saveUserFile(createFolderContext.getParentId(),
                createFolderContext.getFolderName(),
                FolderFlagEnum.YES,
                null,
                null,
                createFolderContext.getUserId(),
                null);
    }

    /**
     * 查询用户根文件夹信息
     * @param userId
     * @return
     */
    @Override
    public RPanUserFile getUserRootFile(Long userId) {
        QueryWrapper queryWrapper = new QueryWrapper();
        queryWrapper.eq("user_id", userId);
        queryWrapper.eq("parent_id", FileConstants.TOP_PARENT_ID);
        queryWrapper.eq("del_flag", DelFlagEnum.NO.getCode());
        queryWrapper.eq("folder_flag", FolderFlagEnum.YES.getCode());
        return getOne(queryWrapper);
    }

    /**
     * 查询用户的文件列表
     * @param context
     * @return
     */
    @Override
    public List<RPanUserFileVO> getFileList(QueryFileListContext context) {

        //说明获取的是正常的文件（点击文件列表的时候用的）  这个判断逻辑是用来处理删除文件夹但是不能对文件夹中的子文件进行删除标识用的处理逻辑
        if (DelFlagEnum.NO.getCode().equals(context.getDelFlag())){
            //获取可能没有删除标识的文件集合  但是这里面的文件有一些是已经到回收站的了  所以要做展示数据的过滤处理
            List<RPanUserFileVO> maybeNoDeleteFileList = baseMapper.selectFileList(context);

            //获取所有已经删除的文件夹列表的id
            context.setDelFlag(DelFlagEnum.YES.getCode());
            context.setFileTypeArray(null);
            context.setFolderFlag(1);
            List<RPanUserFileVO> resultList = baseMapper.selectFileList(context);
            List<Long> folderIdListInRecycle = new ArrayList<>();
            if (!resultList.isEmpty()){
                for (RPanUserFileVO vo : resultList) {
                    folderIdListInRecycle.add(vo.getFileId());
                }
            }
            //获取文件夹下的所有子文件id
            List<Long> allFileIdInRecycleList = iUserFileService.findAllFileRecordsByFileIdList(folderIdListInRecycle).stream().map(s -> s.getFileId()).collect(Collectors.toList());
            //从结果中过滤掉已经删除的子文件
            List<RPanUserFileVO> result = new ArrayList<>();
            for (RPanUserFileVO rPanUserFileVO : maybeNoDeleteFileList) {
                if (Objects.nonNull(rPanUserFileVO)){
                    if (allFileIdInRecycleList.contains(rPanUserFileVO.getFileId())){
                        continue;
                    }else {
                        result.add(rPanUserFileVO);
                    }
                }
            }


            // 为视频文件添加封面帧，截帧的时候没有发生异常
            List<RPanUserFileVO> resultVo = toUserAssemblyVideoCover(result);
            return resultVo;
        }

        // 什么情况会触发这个if 外面的逻辑？ 目前还不知道
        List<RPanUserFileVO> rPanUserFileVOS = baseMapper.selectFileList(context);
        return toUserAssemblyVideoCover(rPanUserFileVOS);
    }



    /**
     * 为用户拥有的视频文件进行封面截帧
     * 注意：这个视频封面截帧的逻辑没有问题，但是不应该写在这个查询接口进行截帧，但是为了不影响系统的其他文件上传功能，所以就只能先这样了，因为这个截帧功能是在所有上传功能完成之后补充的。。
     * @param result
     * @return
     */
    private List<RPanUserFileVO> toUserAssemblyVideoCover(List<RPanUserFileVO> result) {
        // 获取视频类型的文件id集合
        List<Long> fileIdList = result.stream().filter(v -> v.getFileType() == FileConstants.VIDEO_TYPE).map(RPanUserFileVO::getFileId).collect(Collectors.toList());
        if (fileIdList.isEmpty()){
            return result;
        }
        QueryWrapper<RPanUserFile> queryWrapper  = new QueryWrapper<>();
        // 过滤掉删除的视频文件
        queryWrapper.select( "real_file_id").eq("user_id", UserIdUtil.get()).in("file_id", fileIdList).eq("del_flag",false);
        List<RPanUserFile> userFiles = rPanUserFileMapper.selectList(queryWrapper);
        List<Long> realFileIdList = userFiles.stream().filter(v -> v.getRealFileId() != 0).map(RPanUserFile::getRealFileId).collect(Collectors.toList());

        if (realFileIdList.isEmpty()){
            return result;
        }

        // 通过真实地址id查询视频文件的真实路径
        QueryWrapper<RPanFile> queryWrapper2  = new QueryWrapper<>();
        queryWrapper2.select( "file_id", "filename", "real_path").in("file_id", realFileIdList);
        // 这里拿到了视频类型的文件的真实路径
        List<RPanFile> rPanFileList = rPanFileMapper.selectList(queryWrapper2);
        Map<Long, String> fileToRealPathMap = rPanFileList.stream().collect(Collectors.toMap(RPanFile::getFileId, RPanFile::getRealPath));

        // 这里之所以使用base64，是因为如果在上传的时候就把这个封面截取出来也行，但是目前这个系统直接修改上传功能设计到了3个接口，并且修改起来还有点麻烦
        // 主要是怕影响分片上传，秒传等相关接口的功能，所以还是就在查询接口这里做了，这样的话只需要修改一个接口就行，但是每次请求的耗时可能就会变长
        // todo 这里如果耗时比较严重的话，后面可以使用线程池来进行操作，测试了一下一个64mb的视频的截取差不多要250毫秒
        // 优化：把每个视频的封面base64存放在Redis也行，使用视频文件的唯一标识码来做key，value就是这个base64，先查缓存，没有再解析并且解析的时候可以再使用多线程
        for (RPanUserFileVO rPanUserFileVO : result) {
             if (rPanUserFileVO.getFileType() == FileConstants.VIDEO_TYPE){
                 Long realFileId = rPanUserFileVO.getRealFileId();
                 String base64String = null;
                 String identifier = rPanUserFileVO.getIdentifier();
                 String key = FileConstants.VIDEO_FIRST_IMAGE + identifier;

                 Object value = redisTemplate.opsForValue().get(key);
                 if (value != null){
                     // Redis中有这个视频的封面
                     base64String = value.toString();
                     rPanUserFileVO.setVideoFirstFrameString(base64String);
                     // 数据脱敏
                     rPanUserFileVO.setIdentifier(null);
                 }else {
                     // Redis中没有这个视频的封面，需要进行视频获取，截帧，转换，存储到Redis
                     try {
                         String fileRealPathString = fileToRealPathMap.get(realFileId);
                         long startTime = System.currentTimeMillis();
                         byte[] data = VideoUtil.getVideoFirstFrame(fileRealPathString);
                         long endTime = System.currentTimeMillis();
                         log.info("提取《"+rPanUserFileVO.getFilename()+"》视频的封面耗时: " + (endTime - startTime) + " 毫秒");

                         base64String = Base64.getEncoder().encodeToString(data);
                     }catch (Exception e){
                         log.error("为" + UserIdUtil.get() + "用户进行视频封面截帧发生异常：" + e.getMessage());
                         rPanUserFileVO.setVideoFirstFrameString("视频封面加载异常");
                         // 数据脱敏
                         rPanUserFileVO.setIdentifier(null);
                         // 跳过当前循环，直接进行下一次循环，这样就不会把脏数据存到Redis
                         continue;
                     }
                     rPanUserFileVO.setVideoFirstFrameString(base64String);
                     // 数据脱敏
                     rPanUserFileVO.setIdentifier(null);
                     // 文件真实地址标识 作为封面缓存中的key，成功解析之后我们再进行缓存保存
                     // 思考，优化方案：把封面的data数组存储到Redis，然后再在程序中进行转换，但是这样就会导致每次都需要进行转换，空间？性能资源？
                     // 或者是在Redis存储二进制数组也行，然后前端把二进制的数据转换成图片，内存使用减少，服务器性能资源使用减少。
                     redisTemplate.opsForValue().set(key,base64String);
                 }

             }
        }

        return result;
    }

    /**
     * 更新文件名称
     * 1、校验更新文件名称的条件
     * 2、执行更新文件的操作
     * @param context
     */
    @Override
    public void updateFilename(UpdateFilenameContext context) {
        checkUpdateFilenameCondition(context);
        doUpdateFilename(context);
    }

    /**
     * 批量用户删除文件
     * 1、校验删除的条件
     * 2、执行批量删除的动作
     * 3、发布批量删除文件的事件，给其他模块订阅使用  比如会影响分享模块的文件 通过发布订阅模式来进行解耦
     * @param context
     */
    @Override
    public void deleteFile(DeleteFileContext context) {
        checkFileDeleteCondition(context);
        doDeleteFile(context);
        //todo 这里项目部署后要额外再测测 由于这里使用异步的原因 文件删除成功后虽然会执行这个后置事件但是为什么对后置事件中的监听业务进行打断点，但是不生效？
        afterFileDelete(context);
    }

    /**
     * 文件秒传
     * 1、通过文件的唯一标识，查找对应的实体文件记录
     * 2、如果没有查到，直接返回秒传失败
     * 3、如果查到记录，直接挂载关联关系，返回秒传成功即可
     * @param context
     * @return true 代表用户之前上传过相同文件并成功挂在了关联关系 false 用户没有上传过该文件，请手动执行上传逻辑
     */
    @Override
    public boolean secUpload(SecUploadFileContext context) {
        //高并发情况下，同一用户可能会上传多份相同的秒传文件 我们只需要取一份来判断就行
        List<RPanFile> fileList = getFileListByUserIdAndIdentifier(context.getUserId(), context.getIdentifier());
        if (CollectionUtils.isNotEmpty(fileList)) {
            RPanFile record = fileList.get(RPanConstants.ZERO_INT);
            saveUserFile(context.getParentId(),
                    context.getFilename(),
                    FolderFlagEnum.NO,
                    FileTypeEnum.getFileTypeCode(FileUtils.getFileSuffix(context.getFilename())),
                    record.getFileId(),
                    context.getUserId(),
                    record.getFileSizeDesc());
            return true;
        }
        return false;
    }

    /**
     * 单文件上传
     * 1、上传文件并保存实体文件的记录
     * 2、保存用户文件的关系记录
     * @param context
     */
    @Transactional(rollbackFor = Exception.class) //因为这里有两次的保存操作 要么都成功要么都失败
    @Override
    public void upload(FileUploadContext context) {
        //上传文件涉不仅仅是要保存文件表的信息 还要把与文件表相关联的表都插入信息
        saveFile(context); //涉及到文件在物理地址的保存
        saveUserFile(context.getParentId(),
                context.getFilename(),
                FolderFlagEnum.NO,
                FileTypeEnum.getFileTypeCode(FileUtils.getFileSuffix(context.getFilename())),
                context.getRecord().getFileId(),
                context.getUserId(),
                context.getRecord().getFileSizeDesc());
    }

    /**
     * 文件分片上次
     * 1、上次文件实体
     * 2、保存文件分片记录
     * 3、校验分片是否完全上传
     * @param context
     * @return
     */
    @Override
    public FileChunkUploadVO chunkUpload(FileChunkUploadContext context) {
        //文件的分片的真实地址现在还没被设置  会在存储引擎成功存储文件分片之后的方法中进行设置
        FileChunkSaveContext fileChunkSaveContext = fileConverter.fileChunkUploadContext2FileChunkSaveContext(context);
        iFileChunkService.saveChunkFile(fileChunkSaveContext);
        FileChunkUploadVO vo = new FileChunkUploadVO();
        vo.setMergeFlag(fileChunkSaveContext.getMergeFlagEnum().getCode());
        return vo;
    }

    /**
     * 查询用户已上传的分片列表
     * 1、查询已上传的分片列表
     * 2、封装返回实体
     * @param context
     * @return
     */
    @Override
    public UploadedChunksVO getUploadedChunks(QueryUploadedChunksContext context) {
        QueryWrapper queryWrapper = Wrappers.query();
        //查指定的一个字段
        queryWrapper.select("chunk_number");
        queryWrapper.eq("identifier", context.getIdentifier());
        queryWrapper.eq("create_user", context.getUserId());
        //过期时间要晚于当前的时间 表示还没过期的分片
        queryWrapper.gt("expiration_time", new Date());

        //listObjs查指定的一个字段 然后查询结果是集合  如果是查询多个字段那就使用listMap
        //value表示的是chunk_number字段
        List<Integer> uploadedChunks = iFileChunkService.listObjs(queryWrapper, value -> (Integer) value);

        UploadedChunksVO vo = new UploadedChunksVO();
        vo.setUploadedChunks(uploadedChunks);
        return vo;
    }

    /**
     * 文件分片合并
     * 1、文件分片物理合并
     * 2、保存文件实体记录
     * 3、保存文件用户关系映射
     * @param context
     */
    @Override
    public void mergeFile(FileChunkMergeContext context) {
        mergeFileChunkAndSaveFile(context);
        saveUserFile(context.getParentId(),
                context.getFilename(),
                FolderFlagEnum.NO,
                FileTypeEnum.getFileTypeCode(FileUtils.getFileSuffix(context.getFilename())),
                context.getRecord().getFileId(),
                context.getUserId(),
                context.getRecord().getFileSizeDesc());
    }

    /**
     * 文件下载
     * 1、参数校验：校验参数是否存在，文件是否属于该用户
     * 2、校验该文件是不是一个文件夹
     * 3、执行下载的动作
     * @param context
     */
    @Override
    public void download(FileDownloadContext context) {
        RPanUserFile record = getById(context.getFileId());
        checkOperatePermission(record, context.getUserId());
        if (checkIsFolder(record)) {
            throw new RPanBusinessException("文件夹暂不支持下载");
        }
        doDownload(record, context.getResponse());
    }

    /**
     * 文件预览
     * 1、参数校验：校验参数是否存在，文件是否属于该用户
     * 2、校验该文件是不是一个文件夹
     * 3、执行预览的动作
     * @param context
     */
    @Override
    public void preview(FilePreviewContext context) {
        RPanUserFile record = getById(context.getFileId());
        checkOperatePermission(record, context.getUserId());
        if (checkIsFolder(record)) {
            throw new RPanBusinessException("文件夹暂不支持下载");
        }
        doPreview(record, context.getResponse());
    }

    /**
     * 查询文件夹树
     * 1、查询出该用户的所有文件夹列表
     * 2、查询出来后，直接在内存中拼装文件夹树
     * @param context
     * @return
     */
    @Override
    public List<FolderTreeNodeVO> getFolderTree(QueryFolderTreeContext context) {
        List<RPanUserFile> folderRecords = queryFolderRecords(context.getUserId());
        List<FolderTreeNodeVO> result = assembleFolderTreeNodeVOList(folderRecords);
        return result;
    }

    /**
     * 文件转移
     * 1、权限校验
     * 2、执行动作
     * @param context
     */
    @Override
    public void transfer(TransferFileContext context) {
        checkTransferCondition(context);
        doTransfer(context);
    }

    /**
     * 文件批量复制
     * 1、条件校验
     * 2、执行复制
     * @param context
     */
    @Override
    public void copy(CopyFileContext context) {
        checkCopyCondition(context);
        doCopy(context);
    }

    /**
     * 文件搜索
     * 1、执行文件搜索
     * 2、拼装文件的父文件夹名称
     * 3、执行文件搜索的后置动作
     * @param context
     * @return
     */
    @Override
    public List<FileSearchResultVO> search(FileSearchContext context) {
        List<FileSearchResultVO> result = doSearch(context);
        fillParentFilename(result);
        afterSearch(context);
        return result;
    }


    /**
     * 获取面包屑列表
     * 1、获取用户所有文件夹信息
     * 2、拼接需要用到的面包屑的列表
     * @param context
     * @return
     */
    @Override
    public List<BreadcrumbVO> getBreadcrumbs(QueryBreadcrumbsContext context) {
        //查询用户的所有文件夹列表
        List<RPanUserFile> folderRecords = queryFolderRecords(context.getUserId());
        //key是文件id value是BreadcrumbVO自己
        Map<Long, BreadcrumbVO> prepareBreadcrumbVOMap = folderRecords.stream().map(BreadcrumbVO::transfer).collect(Collectors.toMap(BreadcrumbVO::getId, a -> a));
        BreadcrumbVO currentNode;
        Long fileId = context.getFileId();
        //用到了链表  通过当前文件夹查询其父文件夹 直到查询到根节点
        //每次循环都会将当前节点插入到结果列表的开头，而不是覆盖前面的元素  覆盖的话是set
        List<BreadcrumbVO> result = Lists.newLinkedList();
        do {
            currentNode = prepareBreadcrumbVOMap.get(fileId);
            if (Objects.nonNull(currentNode)) {
                result.add(0, currentNode);
                fileId = currentNode.getParentId();
            }
        } while (Objects.nonNull(currentNode));
        return result;
    }

    /**
     * 递归查询所有的子文件夹信息 前面的查询文件夹树之所以不使用递归 是因为一个用户所拥有的文件夹数量是有限的,但是彻底删除文件记录
     * 这个业务中，删除的文件数量是不可控的，在这种不可控的业务中，要优先保证业务的正常执行，然后再考虑效率。
     * @param records
     * @return
     */
    @Override
    public List<RPanUserFile> findAllFileRecords(List<RPanUserFile> records) {
        //复制一份文件记录表 用来存储【所有的】删除文件  对records变量获取到适合的结果存储到这个result，可以避免抛出遍历中修改集合元素的error
        List<RPanUserFile> result = Lists.newArrayList(records);
        if (CollectionUtils.isEmpty(result)) {
            return result;
        }
        //准备删除的文件记录中文件夹的数量  如果没有文件夹那不用进行递归
        long folderCount = result.stream().filter(record -> Objects.equals(record.getFolderFlag(), FolderFlagEnum.YES.getCode())).count();
        if (folderCount == 0) {
            return result;
        }
        //对文件列表进行遍历  是文件夹的话就执行递归把其所有的子文件查询出来
        records.stream().forEach(record -> doFindAllChildRecords(result, record));
        return result;
    }

    /**
     * 递归查询所有的子文件信息
     * @param fileIdList
     * @return
     */
    @Override
    public List<RPanUserFile> findAllFileRecordsByFileIdList(List<Long> fileIdList) {
        if (CollectionUtils.isEmpty(fileIdList)) {
            return Lists.newArrayList();
        }
        List<RPanUserFile> records = listByIds(fileIdList);
        if (CollectionUtils.isEmpty(records)) {
            return Lists.newArrayList();
        }
        return findAllFileRecords(records);
    }

    /**
     * 实体转换
     * @param records
     * @return
     */
    @Override
    public List<RPanUserFileVO> transferVOList(List<RPanUserFile> records) {
        if (CollectionUtils.isEmpty(records)) {
            return Lists.newArrayList();
        }
        return records.stream().map(fileConverter::rPanUserFile2RPanUserFileVO).collect(Collectors.toList());
    }

    /**
     * 文件下载 不校验用户是否是否是上传用户
     * @param context
     */
    @Override
    public void downloadWithoutCheckUser(FileDownloadContext context) {
        RPanUserFile record = getById(context.getFileId());
        if (Objects.isNull(record)) {
            throw new RPanBusinessException("当前文件记录不存在");
        }
        if (checkIsFolder(record)) {
            throw new RPanBusinessException("文件夹暂不支持下载");
        }
        doDownload(record, context.getResponse());
    }


    @Override
    public byte[] previewOffice(FilePreviewContext context) throws IOException {
        // 获取用户与文件的关系
        RPanUserFile record = getById(context.getFileId());
        checkOperatePermission(record, context.getUserId());
        if (checkIsFolder(record)) {
            throw new RPanBusinessException("文件夹暂不支持下载");
        }
        // 获取文件的真实存储记录与真实路径
        RPanFile realFileRecord = iFileService.getById(record.getRealFileId());
        if (Objects.isNull(realFileRecord)) {
            throw new RPanBusinessException("当前的文件记录不存在");
        }
        String realPath = realFileRecord.getRealPath();
        Path filePath = Paths.get(realPath);

        // 小型文件的读取
        byte[] data = Files.readAllBytes(filePath);
        //byte[] data = FileUtils.readFileToByteArray(realPath);

        if (Objects.isNull(data)){
            return new byte[0];
        }

        return data;

    }

    /**
     * 递归查询所有的子文件列表
     * 忽略是否删除的标识  -- 本来就是删除
     * @param result
     * @param record
     */
    private void doFindAllChildRecords(List<RPanUserFile> result, RPanUserFile record) {
        //中断条件
        if (Objects.isNull(record)) {
            return;
        }
        if (!checkIsFolder(record)) {
            return;
        }
        //查询当前文件夹下的所有子文件记录  如果是空那么停止对当前文件夹的后续操作
        List<RPanUserFile> childRecords = findChildRecordsIgnoreDelFlag(record.getFileId());
        if (CollectionUtils.isEmpty(childRecords)) {
            return;
        }
        //如果不是空  那么把查询出来的子文件添加到结果中
        result.addAll(childRecords);
        //对查询出来的子文件记录中的所有文件夹进行递归
        childRecords.stream()
                .filter(childRecord -> FolderFlagEnum.YES.getCode().equals(childRecord.getFolderFlag()))
                .forEach(childRecord -> doFindAllChildRecords(result, childRecord));
    }

    /**
     * 查询文件夹下面的文件记录 忽略删除标识
     * @param fileId
     * @return
     */
    private List<RPanUserFile> findChildRecordsIgnoreDelFlag(Long fileId) {
        QueryWrapper queryWrapper = Wrappers.query();
        queryWrapper.eq("parent_id", fileId);
        List<RPanUserFile> childRecords = list(queryWrapper);
        return childRecords;
    }


    /**
     * 搜索文件的后置操作
     * 发布文件搜索的事件  给用户的建议条：搜索文件的历史
     * @param context
     */
    private void afterSearch(FileSearchContext context) {
        UserSearchEvent event = new UserSearchEvent(this,context.getKeyword(),context.getUserId());
        applicationContext.publishEvent(event);
    }

    /**
     * 填充文件列表的父文件名称
     * @param result
     */
    private void fillParentFilename(List<FileSearchResultVO> result) {
        if (CollectionUtils.isEmpty(result)) {
            return;
        }
        List<Long> parentIdList = result.stream().map(FileSearchResultVO::getParentId).collect(Collectors.toList());
        List<RPanUserFile> parentRecords = listByIds(parentIdList);
        //list转换成map  把文件的id作为key value 是文件的name 文件的父文件的key-value就相当于这个map中的一个子集
        Map<Long, String> fileId2filenameMap = parentRecords.stream().collect(Collectors.toMap(RPanUserFile::getFileId, RPanUserFile::getFilename));
        result.stream().forEach(vo -> vo.setParentFilename(fileId2filenameMap.get(vo.getParentId())));
    }

    /**
     * 搜索文件列表  todo  看看是否后续代码需要复原
     * @param context
     * @return
     */
    private List<FileSearchResultVO> doSearch(FileSearchContext context) {
        //获取搜索中的所有结果
        List<FileSearchResultVO> SearchResultList = baseMapper.searchFile(context);
        //查询用户在回收站中的文件夹id集合
        QueryFileListContext queryFileListContext = new QueryFileListContext();
        queryFileListContext.setUserId(context.getUserId());
        queryFileListContext.setDelFlag(DelFlagEnum.YES.getCode());
        List<Long> recycleFolderIdList = iUserFileService.getFileList(queryFileListContext).stream().map(r -> r.getFileId()).collect(Collectors.toList());
        //获取用户在回收站中所有文件夹中的所有子文件的id
        List<Long> allFileIdInRecycleList = iUserFileService.findAllFileRecordsByFileIdList(recycleFolderIdList).stream().map(r -> r.getFileId()).collect(Collectors.toList());
        //从搜索结果中过滤掉已经删除的数据
        List<FileSearchResultVO> result = SearchResultList.stream()
                .filter(fileSearchResultVO -> !allFileIdInRecycleList.stream().anyMatch(id -> id.equals(fileSearchResultVO.getFileId())))
                .collect(Collectors.toList());

        return result;
//        return baseMapper.searchFile(context);
    }

    /**
     * 执行文件复制的动作
     * @param context
     */
    private void doCopy(CopyFileContext context) {
        //如果复制的文件夹  那么前端只会传 这个文件夹的id  和 目标文件夹id过来
        List<RPanUserFile> prepareRecords = context.getPrepareRecords();
        if (CollectionUtils.isNotEmpty(prepareRecords)) {
            List<RPanUserFile> allRecords = Lists.newArrayList();
            //对所有需要进行复制的文件及文件夹进行遍历操作 把当前文件及其文件夹下的所有文件进行信息更新并且存储到allRecords
            prepareRecords.stream().forEach(record -> assembleCopyChildRecord(allRecords, record, context.getTargetParentId(), context.getUserId()));
            if (!saveBatch(allRecords)) {
                throw new RPanBusinessException("文件复制失败");
            }
        }
    }

    /**
     * 拼装当前文件记录以及其所有的子文件记录
     * @param allRecords 批量复制的文件中所有重新更新完成的文件实体对象的集合
     * @param record 当前文件夹下的子文件实体对象
     * @param targetParentId
     * @param userId
     */
    private void assembleCopyChildRecord(List<RPanUserFile> allRecords, RPanUserFile record, Long targetParentId, Long userId) {
        //这个newFileId提前保存下来是用来保存复制的文件夹的树型结构的  递归调用的时候目标文件夹id用的就是这个新文件夹的id
        Long newFileId = IdUtil.get();
        Long oldFileId = record.getFileId();

        //先更新文件实体的信息 这里的文件实体包含文件和文件夹  是文件夹的话下面会进行单独的递归操作  但是文件夹中的树级结构都是得到了更新
        record.setParentId(targetParentId);
        record.setFileId(newFileId);
        record.setUserId(userId);
        record.setCreateUser(userId);
        record.setCreateTime(new Date());
        record.setUpdateUser(userId);
        record.setUpdateTime(new Date());
        handleDuplicateFilename(record);
        allRecords.add(record);

        //如果它是文件夹那么我们就查询该文件夹的子文件
        if (checkIsFolder(record)) {
            List<RPanUserFile> childRecords = findChildRecords(oldFileId);
            if (CollectionUtils.isEmpty(childRecords)) {
                return;
            }
            //如果子文件夹中还有文件夹 那么就进行递归
            childRecords.stream().forEach(childRecord -> assembleCopyChildRecord(allRecords, childRecord, newFileId, userId));
        }
    }

    /**
     * 查找下一级的文件记录
     * 以自己作为parentId来进行查询
     * @param parentId
     * @return
     */
    private List<RPanUserFile> findChildRecords(Long parentId) {
        QueryWrapper queryWrapper = Wrappers.query();
        queryWrapper.eq("parent_id", parentId);
        queryWrapper.eq("del_flag", DelFlagEnum.NO.getCode());
        return list(queryWrapper);
    }

    /**
     * 文件复制条件检查
     * 1、目标文件必须是一个文件夹
     * 2、选中的要转移的文件列表中不能含有目标文件夹以及其子文件夹  防止循环依赖的产生
     * @param context
     */
    private void checkCopyCondition(CopyFileContext context) {
        Long targetParentId = context.getTargetParentId();
        if (!checkIsFolder(getById(targetParentId))) {
            throw new RPanBusinessException("目标文件不是一个文件夹");
        }
        List<Long> fileIdList = context.getFileIdList();
        List<RPanUserFile> prepareRecords = listByIds(fileIdList);
        context.setPrepareRecords(prepareRecords);
        if (checkIsChildFolder(prepareRecords, targetParentId, context.getUserId())) {
            throw new RPanBusinessException("目标文件夹ID不能是选中文件列表的文件夹ID或其子文件夹ID");
        }
    }


    /**
     * 执行文件转移的动作
     * @param context
     */
    private void doTransfer(TransferFileContext context) {
        List<RPanUserFile> prepareRecords = context.getPrepareRecords();
        prepareRecords.stream().forEach(record -> {
            record.setParentId(context.getTargetParentId());
            record.setUserId(context.getUserId());
            record.setCreateUser(context.getUserId());
            record.setCreateTime(new Date());
            record.setUpdateUser(context.getUserId());
            record.setUpdateTime(new Date());
            handleDuplicateFilename(record);
        });
        if (!updateBatchById(prepareRecords)) {
            throw new RPanBusinessException("文件转移失败");
        }
    }

    /**
     * 校验文件批量转移的权限
     * 1、目标文件必须是一个文件夹
     * 2、选中的要转移的文件列表中不能含有目标文件夹以及其子文件夹  防止循环依赖的产生
     * @param context
     */
    private void checkTransferCondition(TransferFileContext context) {
        Long targetParentId = context.getTargetParentId();
        if (!checkIsFolder(getById(targetParentId))) {
            throw new RPanBusinessException("非法操作，文件只能转移到文件夹下");
        }
        //查询要转移的文件的文件实体信息
        List<Long> fileIdList = context.getFileIdList();
        List<RPanUserFile> prepareRecords = listByIds(fileIdList);
        //给下游执行文件的转移使用
        context.setPrepareRecords(prepareRecords);

        //校验目标文件夹是不是该文件夹的子文件夹
        if (checkIsChildFolder(prepareRecords, targetParentId, context.getUserId())) {
            throw new RPanBusinessException("目标文件夹ID不能是选中文件列表的文件夹ID或其子文件夹ID");
        }
    }

    /**
     * 校验目标文件夹ID是都是要操作的文件记录的文件夹ID以及其子文件夹ID
     * 1、如果要操作的文件列表中没有文件夹，那就直接返回false
     * 2、如果存在文件夹，那就拼装文件夹ID以及所有子文件夹ID，判断存在即可
     * @param prepareRecords
     * @param targetParentId
     * @param userId
     * @return
     */
    private boolean checkIsChildFolder(List<RPanUserFile> prepareRecords, Long targetParentId, Long userId) {
        //获取要移动的文件中的文件夹  用于下面的过滤操作
        prepareRecords = prepareRecords.stream().filter(record -> Objects.equals(record.getFolderFlag(), FolderFlagEnum.YES.getCode())).collect(Collectors.toList());
        if (CollectionUtils.isEmpty(prepareRecords)) {
            return false;
        }
        //查询用户所有的有效文件夹
        List<RPanUserFile> folderRecords = queryFolderRecords(userId);
        //map的key是文件夹的parentId
        Map<Long, List<RPanUserFile>> folderRecordMap = folderRecords.stream().collect(Collectors.groupingBy(RPanUserFile::getParentId));
        //记录保存不可用的文件记录列表 因为要转移的文件中的文件夹是不能再作为转移的目标对象的
        List<RPanUserFile> unavailableFolderRecords = Lists.newArrayList();
        unavailableFolderRecords.addAll(prepareRecords);
        prepareRecords.stream().forEach(record -> findAllChildFolderRecords(unavailableFolderRecords, folderRecordMap, record));

        List<Long> unavailableFolderRecordIds = unavailableFolderRecords.stream().map(RPanUserFile::getFileId).collect(Collectors.toList());
        return unavailableFolderRecordIds.contains(targetParentId);
    }

    /**
     *查找文件夹的所有子文件夹记录
     * @param unavailableFolderRecords
     * @param folderRecordMap 该对象是通过parentId分组之后的对象 key是parentId value是当前文件夹下的子文件夹集合
     * @param record 文件记录
     */
    private void findAllChildFolderRecords(List<RPanUserFile> unavailableFolderRecords, Map<Long, List<RPanUserFile>> folderRecordMap, RPanUserFile record) {
        if (Objects.isNull(record)) {
            return;
        }
        //获取文件夹下的子文件夹记录
        List<RPanUserFile> childFolderRecords = folderRecordMap.get(record.getFileId());
        if (CollectionUtils.isEmpty(childFolderRecords)) {
            return;
        }
        unavailableFolderRecords.addAll(childFolderRecords);
        //对当前文件夹下的所有其他文件夹进行递归查询
        childFolderRecords.stream().forEach(childRecord -> findAllChildFolderRecords(unavailableFolderRecords, folderRecordMap, childRecord));
    }

    /**
     * 拼装文件夹树
     * @param folderRecords
     * @return
     */
    private List<FolderTreeNodeVO> assembleFolderTreeNodeVOList(List<RPanUserFile> folderRecords) {
        if (CollectionUtils.isEmpty(folderRecords)) {
            return Lists.newArrayList();
        }
        //把获取到的文件夹列表信息进行映射转换(把文件信息转换成vo)  此时还是平级的结构
        List<FolderTreeNodeVO> mappedFolderTreeNodeVOList = folderRecords.stream().map(fileConverter::rPanUserFile2FolderTreeNodeVO).collect(Collectors.toList());

        //分组是关键！！！分组后内存中的对象还是直接引用之前的对象  并没有在堆中进行对象的复制来操作！
        //对所有的数据使用parentId进行分组 分组之后得到的是一个map map的key是文件夹的parentId  value是key对应的文件夹下的所有一级子文件夹
        Map<Long, List<FolderTreeNodeVO>> mappedFolderTreeNodeVOMap = mappedFolderTreeNodeVOList.stream().collect(Collectors.groupingBy(FolderTreeNodeVO::getParentId));

        //为各个文件夹添加一级子文件夹信息
        for (FolderTreeNodeVO node : mappedFolderTreeNodeVOList) {
            //获取每个文件夹下的一级子文件夹  这里应该也可以通过parentId来进行获取？不能 如果使用parentId来获取的话会导致下面的addAll添加的子文件夹与当前FolderTreeNodeVO不对应
            List<FolderTreeNodeVO> children = mappedFolderTreeNodeVOMap.get(node.getId());
            if (CollectionUtils.isNotEmpty(children)) {
                //为当前文件夹添加一级子文件夹信息
                node.getChildren().addAll(children);
            }
        }
        //不能直接返回 mappedFolderTreeNodeVOList 因为此时这个mappedFolderTreeNodeVOList是所有文件夹的树级关系 我们只需要一个最顶级的树级结构就行 因为最顶级的树级结构就已经包含了所有文件夹的信息了
        return mappedFolderTreeNodeVOList.stream().filter(node -> Objects.equals(node.getParentId(), FileConstants.TOP_PARENT_ID)).collect(Collectors.toList());
    }

    /**
     * 查询用户所有有效的文件夹信息
     * @param userId
     * @return
     */
    private List<RPanUserFile> queryFolderRecords(Long userId) {
        QueryWrapper queryWrapper = Wrappers.query();
        queryWrapper.eq("user_id", userId);
        queryWrapper.eq("folder_flag", FolderFlagEnum.YES.getCode());
        queryWrapper.eq("del_flag", DelFlagEnum.NO.getCode());
        return list(queryWrapper);
    }

    /**
     * 执行文件预览的动作
     * 1、查询文件的真实存储路径
     * 2、添加跨域的公共响应头
     * 3、委托文件存储引擎去读取文件内容到响应的输出流中
     * @param record
     * @param response
     */
    private void doPreview(RPanUserFile record, HttpServletResponse response) {
        RPanFile realFileRecord = iFileService.getById(record.getRealFileId());
        if (Objects.isNull(realFileRecord)) {
            throw new RPanBusinessException("当前的文件记录不存在");
        }
        addCommonResponseHeader(response, realFileRecord.getFilePreviewContentType());
        realFile2OutputStream(realFileRecord.getRealPath(), response);
    }


    /**
     * 执行文件下载的动作
     * 1、查询文件的真实存储路径
     * 2、添加跨域的公共响应头
     * 3、拼装下载文件的名称、长度等等响应信息
     * 4、委托文件存储引擎去读取文件内容到响应的输出流中
     * @param record
     * @param response
     */
    private void doDownload(RPanUserFile record, HttpServletResponse response) {
        RPanFile realFileRecord = iFileService.getById(record.getRealFileId());
        if (Objects.isNull(realFileRecord)) {
            throw new RPanBusinessException("当前的文件记录不存在");
        }
        //application/octet-stream 是一种通用的二进制流类型，表示未知的二进制数据
        // 对于浏览器来说，如果接收到的响应的 Content-Type 是 application/octet-stream，通常会采取以下行为：
        //1. 下载文件： 浏览器通常会将这种类型的文件作为下载，而不是尝试在浏览器中打开。
        //2. 弹出下载对话框： 浏览器可能会弹出一个下载对话框，让用户选择保存文件的位置和文件名。
        //这种 MIME 类型是一种通用的二进制数据流，不提供有关文件内容的具体信息。因此，浏览器倾向于将其视为需要下载而不是直接在浏览器中渲染。
        addCommonResponseHeader(response, MediaType.APPLICATION_OCTET_STREAM_VALUE);
        addDownloadAttribute(response, record, realFileRecord);
        realFile2OutputStream(realFileRecord.getRealPath(), response);
    }

    /**
     *委托文件存储引擎去读取文件内容并写入到输出流中
     * @param realPath
     * @param response
     */
    private void realFile2OutputStream(String realPath, HttpServletResponse response) {
        try {
            ReadFileContext context = new ReadFileContext();
            context.setRealPath(realPath);
            context.setOutputStream(response.getOutputStream());
            storageEngine.realFile(context);
        } catch (IOException e) {
            log.error("文件读取异常：" + e.getMessage());
            throw new RPanBusinessException("文件读取失败");
        }
    }

    /**
     * 添加文件下载的属性信息
     * @param response
     * @param record
     * @param realFileRecord
     */
    private void addDownloadAttribute(HttpServletResponse response, RPanUserFile record, RPanFile realFileRecord) {
        try {
            response.addHeader(FileConstants.CONTENT_DISPOSITION_STR,
                    FileConstants.CONTENT_DISPOSITION_VALUE_PREFIX_STR + new String(record.getFilename().getBytes(FileConstants.GB2312_STR), FileConstants.IOS_8859_1_STR));
        } catch (UnsupportedEncodingException e) {
            e.printStackTrace();
            throw new RPanBusinessException("文件下载失败");
        }
        //文件内容的长度
        response.setContentLengthLong(Long.valueOf(realFileRecord.getFileSize()));
    }

    /**
     * 添加公共的响应头  运行跨域
     * @param response
     * @param contentTypeValue
     */
    private void addCommonResponseHeader(HttpServletResponse response, String contentTypeValue) {
        //清除之前设置的响应信息和状态，确保新的响应能够正确地被处理和渲染
        response.reset();
        HttpUtil.addCorsResponseHeaders(response);
        response.addHeader(FileConstants.CONTENT_TYPE_STR, contentTypeValue);
        response.setContentType(contentTypeValue);
    }

    /**
     * 检查当前文件记录是不是文件夹
     * @param record
     * @return
     */
    private boolean checkIsFolder(RPanUserFile record) {
        if (Objects.isNull(record)) {
            throw new RPanBusinessException("当前文件记录不存在");
        }
        return FolderFlagEnum.YES.getCode().equals(record.getFolderFlag());
    }

    /**
     * 对文件下载进行用户权限校验
     * 1、文件的记录必须存在
     * 2、文件记录的创建者必须是该登录用户
     * @param record
     * @param userId
     */
    private void checkOperatePermission(RPanUserFile record, Long userId) {
        if (Objects.isNull(record)) {
            throw new RPanBusinessException("当前文件记录不存在");
        }
        if (!record.getUserId().equals(userId)) {
            throw new RPanBusinessException("您没有该文件的操作权限");
        }
    }


    /**
     * 合并文件分片并保存物理文件记录
     * @param context
     */
    private void mergeFileChunkAndSaveFile(FileChunkMergeContext context) {
        FileChunkMergeAndSaveContext fileChunkMergeAndSaveContext = fileConverter.fileChunkMergeContext2FileChunkMergeAndSaveContext(context);
        iFileService.mergeFileChunkAndSaveFile(fileChunkMergeAndSaveContext);
        context.setRecord(fileChunkMergeAndSaveContext.getRecord());
    }


    /**
     * 上传文件并保存实体记录
     * 委托给实体文件的service去完成该操作 代码设计原则：service只处理与自己对应的表的业务
     * @param context
     */
    private void saveFile(FileUploadContext context) {
        FileSaveContext fileSaveContext = fileConverter.fileUploadContext2FileSaveContext(context);
        iFileService.saveFile(fileSaveContext);
        context.setRecord(fileSaveContext.getRecord());//如果忘记设置这里的内容的话容易导致下游使用这个数据的时候出现空指针
    }

    /**
     * 根据文件的唯一标识查询用户文件列表
     * @param userId
     * @param identifier
     * @return
     */
    private List<RPanFile> getFileListByUserIdAndIdentifier(Long userId, String identifier) {
        QueryWrapper queryWrapper = Wrappers.query();
        queryWrapper.eq("create_user",userId);
        queryWrapper.eq("identifier",identifier);
        //必须调用list查询 因为文件秒传在高并发的时候 我们并不能保证在全局中同一时间文件的唯一标识查询出来的文件是唯一的  同一时间多个用户秒传相同文件的情况下
        List<RPanFile> list = iFileService.list(queryWrapper);
        return list;
    }


    /**
     * 文件删除的后置操作
     * 对外发布文件删除的事件
     * @param context
     */
    private void afterFileDelete(DeleteFileContext context) {
        DeleteFileEvent deleteFileEvent = new DeleteFileEvent(this,context.getFileIdList());
        applicationContext.publishEvent(deleteFileEvent);
    }

    /**
     * 执行文件删除的操作  实际上是把文件删除字段的标识符给修改
     * todo 最终的bug源头 虽然通过了数据的过滤展示解决了  但是后续看看有没有更好的解决方法
     * @param context
     */
    private void doDeleteFile(DeleteFileContext context) {
        List<Long> fileIdList = context.getFileIdList();
        UpdateWrapper updateWrapper = new UpdateWrapper();
        updateWrapper.in("file_id", fileIdList);
        updateWrapper.set("del_flag", DelFlagEnum.YES.getCode());
        updateWrapper.set("update_time", new Date());
        if (!update(updateWrapper)) {
            throw new RPanBusinessException("文件删除失败");
        }
    }

    /**
     * 删除文件之前的前置校验
     * 1、文件ID合法校验
     * 2、用户拥有删除该文件的权限
     * @param context
     */
    private void checkFileDeleteCondition(DeleteFileContext context) {
        List<Long> fileIdList = context.getFileIdList();

        //第一步校验：去数据库查询的实际文件列表 因为list集合中的元素可以重复 所以不能作为id合法校验的唯一判断标准
        List<RPanUserFile> rPanUserFiles = listByIds(fileIdList);
        if (rPanUserFiles.size() != fileIdList.size()) {
            throw new RPanBusinessException("存在不合法的文件记录");
        }
        //第二步校验：使用set对id集进行校验 避免传过来的id集中有重复的id
        Set<Long> fileIdSet = rPanUserFiles.stream().map(RPanUserFile::getFileId).collect(Collectors.toSet());
        int oldSize = fileIdSet.size();
        fileIdSet.addAll(fileIdList);
        int newSize = fileIdSet.size();
        if (oldSize != newSize) {
            throw new RPanBusinessException("存在不合法的文件记录");
        }
        //校验用户拥有删除该文件的权限
        Set<Long> userIdSet = rPanUserFiles.stream().map(RPanUserFile::getUserId).collect(Collectors.toSet());
        if (userIdSet.size() != 1) {
            throw new RPanBusinessException("存在不合法的文件记录");
        }
        Long dbUserId = userIdSet.stream().findFirst().get();
        if (!Objects.equals(dbUserId, context.getUserId())) {
            throw new RPanBusinessException("当前登录用户没有删除该文件的权限");
        }
    }


    /**
     * 执行文件重命名操作
     * @param context
     */
    private void doUpdateFilename(UpdateFilenameContext context) {
        RPanUserFile entity = context.getEntity();
        entity.setFilename(context.getNewFilename());
        entity.setUpdateUser(context.getUserId());
        entity.setUpdateTime(new Date());
        if (!updateById(entity)) {
            throw new RPanBusinessException("文件重命名失败");
        }
    }

    /**
     * 更新文件名称的条件校验：
     * 1、文件ID是有效的
     * 2、用户有权限更新该文件的文件名称
     * 3、新旧文件的名称不能一样
     * 4、不能使用当前文件夹下面的子文件夹名称
     * @param context
     */
    private void checkUpdateFilenameCondition(UpdateFilenameContext context) {
        Long fileId = context.getFileId();
        RPanUserFile entity = getById(fileId);
        if (Objects.isNull(entity)){
            throw new RPanBusinessException("文件ID无效");
        }
        //只有用户本人才能修改自己的文件夹名称
        if (!Objects.equals(entity.getUserId(), context.getUserId())) {
            throw new RPanBusinessException("当前登录用户没有修改该文件名称的权限");
        }
        if (Objects.equals(entity.getFilename(), context.getNewFilename())) {
            throw new RPanBusinessException("新旧文件名不能一致");
        }
        //校验该文件夹下的新名称是否与该文件的子文件夹的名称相同
        //要查询一个文件夹的兄弟文件夹的名称是否有与自己重复的 -> 因为兄弟文件夹都是指向同一个父级文件夹 所以可以直接查询父文件夹下的文件数量
        QueryWrapper queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("parent_id", entity.getParentId());
        queryWrapper.eq("filename", context.getNewFilename());
        int count = count(queryWrapper);
        if (count > 0) {
            throw new RPanBusinessException("该文件名称已被占用");
        }
        context.setEntity(entity);

    }


    /**
     * 保存用户文件的映射记录  前端传过来的数据 --->  获取与数据库中的字段对应的数据  然后保存到数据库
     * @param parentId
     * @param filename
     * @param folderFlagEnum
     * @param fileType       文件类型（1 普通文件 2 压缩文件 3 excel 4 word 5 pdf 6 txt 7 图片 8 音频 9 视频 10 ppt 11 源码文件 12 csv）
     * @param realFileId
     * @param userId
     * @param fileSizeDesc
     * @return
     */
    private Long saveUserFile(Long parentId,
                              String filename,
                              FolderFlagEnum folderFlagEnum,
                              Integer fileType,
                              Long realFileId,
                              Long userId,
                              String fileSizeDesc) {
        //构建实体  对获取到的信息进行加工转换
        RPanUserFile entity = assembleRPanFUserFile(parentId, userId, filename, folderFlagEnum, fileType, realFileId, fileSizeDesc);
        if (!save((entity))) {
            throw new RPanBusinessException("保存文件信息失败");
        }
        return entity.getFileId();
    }

    /**
     * 用户文件映射关系实体转化
     * 1、构建并填充实体
     * 2、处理文件命名一致的问题  a -> b b(1) b(2)....
     * @param parentId
     * @param userId
     * @param filename
     * @param folderFlagEnum
     * @param fileType
     * @param realFileId
     * @param fileSizeDesc
     * @return
     */
    private RPanUserFile assembleRPanFUserFile(Long parentId, Long userId, String filename, FolderFlagEnum folderFlagEnum, Integer fileType, Long realFileId, String fileSizeDesc) {
        RPanUserFile entity = new RPanUserFile();

        //进行属性设置
        entity.setFileId(IdUtil.get());
        entity.setUserId(userId);
        entity.setParentId(parentId);
        entity.setRealFileId(realFileId);
        entity.setFilename(filename);
        entity.setFolderFlag(folderFlagEnum.getCode());
        entity.setFileSizeDesc(fileSizeDesc);
        entity.setFileType(fileType);
        entity.setDelFlag(DelFlagEnum.NO.getCode());
        entity.setCreateUser(userId);
        entity.setCreateTime(new Date());
        entity.setUpdateUser(userId);
        entity.setUpdateTime(new Date());

        //处理重复的文件名称
        handleDuplicateFilename(entity);

        return entity;

    }

    /**
     * 处理用户重复名称
     * 如果【同一文件夹】下面有文件名称重复
     * 按照系统级规则重命名文件  a -> b b(1) b(2)....
     * @param entity
     */
    private void handleDuplicateFilename(RPanUserFile entity) {
        String filename = entity.getFilename(),
                newFilenameWithoutSuffix, //没有后缀名的文件名   用于查询文件名用的
                newFilenameSuffix; //文件后缀   用于拼接文件的时候用的
        //判断这个点的位置在哪里
        int newFilenamePointPosition = filename.lastIndexOf(RPanConstants.POINT_STR);
        //如果点的位置为-1 说明这个文件没有后缀名  -->  文件夹
        if (newFilenamePointPosition == RPanConstants.MINUS_ONE_INT) {
            newFilenameWithoutSuffix = filename;
            //后缀为空
            newFilenameSuffix = StringUtils.EMPTY;
        } else {
            //说明是文件
            //newFilenameWithoutSuffix 没有后缀名的name
            newFilenameWithoutSuffix = filename.substring(RPanConstants.ZERO_INT, newFilenamePointPosition);
            //获取文件的后缀名
            newFilenameSuffix = filename.replace(newFilenameWithoutSuffix, StringUtils.EMPTY);
        }
        //获取当前文件的父级文件下可能存在同名的文件列表/文件夹列表  可能存在 <-> filename%
        List<RPanUserFile> existRecords = getDuplicateFilename(entity, newFilenameWithoutSuffix);
        if (CollectionUtils.isEmpty(existRecords)) {
            return;
        }
        List<String> existFilenames = existRecords.stream().map(RPanUserFile::getFilename).collect(Collectors.toList());

        int count = 1;
        String newFilename;
        //先拼装新文件名称  然后实用拼装的新文件名去和可能重命的文件名进行比较，重名就继续比较
        do {
            newFilename = assembleNewFilename(newFilenameWithoutSuffix, count, newFilenameSuffix);
            count++;
        } while (existFilenames.contains(newFilename));
        entity.setFilename(newFilename);
    }


    /**
     * 拼装新文件名称
     * 拼装规则参考操作系统重复文件名称的重命名规范
     * @param newFilenameWithoutSuffix
     * @param count
     * @param newFilenameSuffix
     * @return
     */
    private String assembleNewFilename(String newFilenameWithoutSuffix, int count, String newFilenameSuffix) {
        String newFilename = new StringBuilder(newFilenameWithoutSuffix)
                .append(FileConstants.CN_LEFT_PARENTHESES_STR)
                .append(count)
                .append(FileConstants.CN_RIGHT_PARENTHESES_STR)
                .append(newFilenameSuffix)
                .toString();
        return newFilename;
    }

    /**
     * 查找同一用户的同一文件夹下面的同种类型的文件的同名文件数量  并且要考虑这个文件没有被标记为删除
     * @param entity
     * @param newFilenameWithoutSuffix 文件夹或者是文件名称（不带后缀）
     * @return
     */
    private List<RPanUserFile> getDuplicateFilename(RPanUserFile entity, String newFilenameWithoutSuffix) {
        QueryWrapper queryWrapper = new QueryWrapper();
        queryWrapper.eq("parent_id", entity.getParentId());
        queryWrapper.eq("folder_flag", entity.getFolderFlag());
        queryWrapper.eq("user_id", entity.getUserId());
        queryWrapper.eq("del_flag", DelFlagEnum.NO.getCode());
        queryWrapper.likeRight("filename", newFilenameWithoutSuffix);
        return list(queryWrapper);
    }

    /**
     * 查找同一文件夹下面的同名文件数量
     * @return
     */
    private int getInSameFolderFileNums(Long parentId,Long realFileId,Long userId) {
        QueryWrapper queryWrapper = new QueryWrapper();
        queryWrapper.eq("parent_id", parentId);
        queryWrapper.eq("real_file_id", realFileId);
        queryWrapper.eq("user_id", userId);
        queryWrapper.eq("del_flag", DelFlagEnum.NO.getCode());
        return count(queryWrapper);
    }


}




