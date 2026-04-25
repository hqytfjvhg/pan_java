package com.imooc.pan.server.modules.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.imooc.pan.cache.core.constants.CacheConstants;
import com.imooc.pan.core.constants.RPanConstants;
import com.imooc.pan.core.exception.RPanBusinessException;
import com.imooc.pan.core.response.ResponseCode;
import com.imooc.pan.core.utils.IdUtil;
import com.imooc.pan.core.utils.JwtUtil;
import com.imooc.pan.core.utils.PasswordUtil;
import com.imooc.pan.server.common.cache.AnnotationCacheService;
import com.imooc.pan.server.common.mail.CustomMailSender;
import com.imooc.pan.server.common.utils.UserIdUtil;
import com.imooc.pan.server.common.utils.VerificationCodeGeneratorUtil;
import com.imooc.pan.server.modules.file.constants.FileConstants;
import com.imooc.pan.server.modules.file.context.CreateFolderContext;
import com.imooc.pan.server.modules.file.entity.RPanUserFile;
import com.imooc.pan.server.modules.file.service.IUserFileService;
import com.imooc.pan.server.modules.user.constants.UserConstants;
import com.imooc.pan.server.modules.user.context.*;
import com.imooc.pan.server.modules.user.converter.UserConverter;
import com.imooc.pan.server.modules.user.entity.RPanUser;
import com.imooc.pan.server.modules.user.po.ResetQuestionAndAnswerPo;
import com.imooc.pan.server.modules.user.po.UserMailPo;
import com.imooc.pan.server.modules.user.service.IUserService;
import com.imooc.pan.server.modules.user.mapper.RPanUserMapper;
import com.imooc.pan.server.modules.user.vo.LoginVo;
import com.imooc.pan.server.modules.user.vo.UserInfoVO;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.Serializable;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
* @author hqy
* @description 针对表【r_pan_user(用户信息表)】的数据库操作Service实现
* @createDate 2024-02-14 10:09:20
*/
@Service(value = "userService")
public class UserServiceImpl extends ServiceImpl<RPanUserMapper, RPanUser> implements IUserService {

    /**
     * Redis验证码过期时间
     */
    private static final long EXPIRATION_TIME_IN_MINUTES = 5;

    @Autowired
    private UserConverter userConverter;

    @Autowired
    private IUserFileService iUserFileService;

    @Autowired
    private CacheManager cacheManager;

    @Autowired
    private CustomMailSender customMailSender;

    @Autowired
    private RedisTemplate<String,Object> redisTemplate;

    //注入接口的话，如果有多个子类，那么会报错，所以需要提前把注入的bean的name使用qualify进行标记
    @Autowired
    @Qualifier(value = "userAnnotationCacheService")
    private AnnotationCacheService<RPanUser> cacheService;

    public UserServiceImpl() {
    }

    /**
     * 用户注册的业务实现
     * 需要实现的功能点：
     * 1、注册用户信息
     * 2、创建新用户的根本目录信息
     *
     * 需要实现的技术难点：
     * 1、该业务是幂等的
     * 2、要保证用户名全局唯一
     *
     * 实现技术难点的处理方案：
     * 1、幂等性通过数据库表【对于用户名字段添加唯一索引】，我们上游业务捕获对应的冲突异常，转化返回用户可以看明白的信息
     *
     * @param userRegisterContext
     * @return
     */
    @Override
    public Long register(UserRegisterContext userRegisterContext) {

        //1、实例化一个对象  对入库的数据用户信息数据进行处理(加密、加属性等操作)
        RPanUser entity = assembleUserEntity(userRegisterContext);
        //2、进行用户的注册
        doRegister(userRegisterContext);
        //3、创建用户的根目录信息
        createUserRootFolder(userRegisterContext);
        return userRegisterContext.getEntity().getUserId();
    }

    /**
     * 用户登录业务实现
     * 1、用户登录信息校验
     * 2、生成一个具有时效性的accessToken
     * 3、将accessToken缓存起来,去实现单机登录  机器A登录的时候B机器也登录,只能保证一台机器登录,使用缓存覆盖的方式实现
     * 实现端之间的登录数量控制也是这个思路实现的,我们这个项目实现的只是简单的单机登录
     * @param userLoginContext
     * @return token
     */
    @Override
    public LoginVo login(UserLoginContext userLoginContext) {
        //校验账号和密码并获取用户实体类
        checkLoginInfo(userLoginContext);
        //生成token，此时传进行来的userLoginContext对象是设置了对象实体类这个数据
        generateAndSaveAccessToken(userLoginContext);
        String token = userLoginContext.getAccessToken();
        LoginVo vo = new LoginVo();
        vo.setToken(token);
        // 标记是否绑定邮箱
        String email = userLoginContext.getEntity().getEmail();
        boolean isBingEmail = false;
        if (StringUtils.isNotBlank(email)){
            isBingEmail = true;
        }
        vo.setBindEmail(isBingEmail);
        vo.setQuestion(userLoginContext.getEntity().getQuestion());
        return vo;
    }

    /**
     * 用户登出
     * 清楚缓存中的用户凭证信息
     * @param userId
     */
    @Override
    public void exit(Long userId) {
        try {
            Cache cache = cacheManager.getCache(CacheConstants.R_PAN_CACHE_NAME);
            //清除缓存中的用户信息
            cache.evict(UserConstants.USER_LOGIN_PREFIX+userId);
        }catch (Exception e){
            e.printStackTrace();
            throw new RPanBusinessException("用户退出登录失败");
        }
    }

    /**
     * 校验用户名称
     * 1、去数据库中查询 发现用户名是有效的话 那么就把密保问题返回给前端
     * @param checkUsernameContext
     * @return 用户名对应的密保问题
     */
    @Override
    public String checkUsername(CheckUsernameContext checkUsernameContext) {
        String question = baseMapper.selectQuestionByUsername(checkUsernameContext.getUsername());
        if (StringUtils.isBlank(question)) {
            throw new RPanBusinessException("没有此用户");
        }
        return question;
    }

    /**
     * 用户忘记密码-校验密保答案
     * @param checkAnswerContext
     * @return 返回的是临时生成的token
     */
    @Override
    public String checkAnswer(CheckAnswerContext checkAnswerContext) {
        QueryWrapper queryWrapper = new QueryWrapper();
        //写的真严谨  自己开始写的话这个eq question 可能想不到
        String dbAnswer = PasswordUtil.encryptPassword(RPanConstants.ANSWER_SALT, checkAnswerContext.getAnswer());
        queryWrapper.eq("username", checkAnswerContext.getUsername());
        queryWrapper.eq("question", checkAnswerContext.getQuestion());
        queryWrapper.eq("answer", dbAnswer);
        //queryWrapper.eq("answer", checkAnswerContext.getAnswer());
        int count = count(queryWrapper);
        if (count == 0) {
            throw new RPanBusinessException("密保答案错误");
        }
        return generateCheckAnswerToken(checkAnswerContext);
    }

    /**
     * 重置用户密码
     * 1、校验token是不是有效
     * 2、重置密码
     * @param resetPasswordContext
     */
    @Override
    public void resetPassword(ResetPasswordContext resetPasswordContext) {
        //校验临时token是否有效和正确
        checkForgetPasswordToken(resetPasswordContext);
        //重置密码
        checkAndResetUserPassword(resetPasswordContext);
    }

    /**
     * 在线修改密码业务逻辑：
     * 1、校验旧密码
     * 2、重置新密码
     * 3、退出当前的登录状态
     * @param changePasswordContext
     */
    @Override
    public void changePassword(ChangePasswordContext changePasswordContext) {
        checkOldPassword(changePasswordContext);
        doChangePassword(changePasswordContext);
        exitLoginStatus(changePasswordContext);
    }

    /**
     * 查询在线用户的基本信息
     * 1、查询用户的基本信息实体
     * 2、查询用户的根文件夹信息
     * 3、拼接VO对象返回
     * @param userId
     * @return
     */
    @Override
    public UserInfoVO info(Long userId) {
        RPanUser entity = getById(userId);
        if (Objects.isNull(entity)) {
            throw new RPanBusinessException("用户信息查询失败");
        }
        //获取用户根目录信息
        RPanUserFile rPanUserFile = getUserRootFileInfo(userId);
        if (Objects.isNull(rPanUserFile)) {
            throw new RPanBusinessException("查询用户根文件夹信息失败");
        }

        return userConverter.assembleUserInfoVO(entity, rPanUserFile);
    }


    @Override
    public boolean getBindEmailVerificationCode(UserMailPo userMailPo) {
        String email = userMailPo.getEmail();
        // 1、校验输入的邮箱是否已经被其他用户绑定
        QueryWrapper queryWrapper = new QueryWrapper();
        queryWrapper.eq("email", email);
        RPanUser rPanUser = getOne(queryWrapper);
        if (rPanUser != null){
            throw new RPanBusinessException("该邮箱已经被绑定，请更换一个新邮箱重新绑定吧 ~ ");
        }

        // 2、生成验证码
        String code = VerificationCodeGeneratorUtil.generateVerificationCode(6);

        // 3、将验证码存入 Redis，如果 key 已存在，则进行覆盖，时间为5分钟，使用过一次时候要记得删除
        redisTemplate.opsForValue().set(email, code, EXPIRATION_TIME_IN_MINUTES, TimeUnit.MINUTES);

        // 4、发送验证码给用户  对验证码部分进行高亮 蓝色 大字号显示
        String codeHighlight = "<span style=\"color: blue; font-weight: bold; font-size: 150%;\">" + code + "</span>";
        String text = "您正在为云盘进行邮箱绑定，验证码为：" + codeHighlight + "，5分钟之内有效，请勿泄露和转发。如非本人操作，请忽略此邮件。";
        try {
            customMailSender.sendEmail(email,text,"云盘账号邮箱绑定");
        }catch (Exception exception){
            log.error("向"+email+"用户发送绑定邮箱验证码异常："+ exception.getMessage());
            // TODO 向运维人员发出预警
            throw new RPanBusinessException("邮件发送异常，异常已告知相关运维人员，问题正在排查中 ~");
        }
        return true;
    }


    @Transactional
    @Override
    public boolean bindEmailToUser(UserMailPo userMailPo) {
        Long userId = UserIdUtil.get();
        String email = userMailPo.getEmail();
        String code = userMailPo.getCode();
        if (StringUtils.isBlank(code)){
            throw new RPanBusinessException("验证码不能为空");
        }
        Object redisCode = redisTemplate.opsForValue().get(email);
        if (Objects.isNull(redisCode)){
            throw new RPanBusinessException("请先获取验证码");
        }
        if (!code.equals(redisCode)){
            throw new RPanBusinessException("验证码错误");
        }
        UpdateWrapper<RPanUser> updateWrapper = new UpdateWrapper<>();
        updateWrapper.eq("user_id", userId);
        updateWrapper.set("email", email);
        // 只更新邮箱字段就行
        int row = baseMapper.update(null, updateWrapper);
        if (row == 1){
            return true;
        }
        return false;
    }

    @Override
    public boolean getLoginVerificationCodeByEmail(UserMailPo userMailPo) {
        String email = userMailPo.getEmail();
        // 1、校验用户是否已经绑定了该邮箱
        QueryWrapper queryWrapper = new QueryWrapper();
        queryWrapper.eq("email", email);
        RPanUser rPanUser = getOne(queryWrapper);
        if (rPanUser == null){
            throw new RPanBusinessException("邮箱不存在，请重新输入 ~");
        }
        // 2、生成验证码
        String code = VerificationCodeGeneratorUtil.generateVerificationCode(6);

        // 3、将验证码存入 Redis，如果 key 已存在，则进行覆盖，时间为5分钟，使用过一次时候要记得删除
        String key = UserConstants.LOGIN + email;
        redisTemplate.opsForValue().set(key, code, EXPIRATION_TIME_IN_MINUTES, TimeUnit.MINUTES);

        // 4、发送验证码给用户  对验证码部分进行高亮 蓝色 大字号显示
        String codeHighlight = "<span style=\"color: blue; font-weight: bold; font-size: 150%;\">" + code + "</span>";
        String text = "您正在使用邮箱登录云盘，验证码为：" + codeHighlight + "，5分钟之内有效，请勿泄露和转发。如非本人操作，请忽略此邮件。";
        try {
            customMailSender.sendEmail(email,text,"云盘登录");
        }catch (Exception exception){
            log.error("向"+email+"用户发送登录验证码异常："+ exception.getMessage());
            throw new RPanBusinessException("邮件发送异常，异常已告知相关运维人员，问题正在排查中 ~");
        }
        return true;
    }

    @Override
    public LoginVo loginByEmail(UserMailPo userMailPo) {
        String email = userMailPo.getEmail();
        String code = userMailPo.getCode();
        if (StringUtils.isBlank(code)){
            throw new RPanBusinessException("请输入验证码 ~ ");
        }
        String key = UserConstants.LOGIN + email;
        Object redisCode = redisTemplate.opsForValue().get(key);
        if (Objects.isNull(redisCode)){
            throw new RPanBusinessException("请先获取验证码 ~ ");
        }
        if (!code.equals(redisCode)){
            throw new RPanBusinessException("验证码错误");
        }
        QueryWrapper queryWrapper = new QueryWrapper();
        queryWrapper.eq("email", email);
        RPanUser entity = getOne(queryWrapper);
        String accessToken = JwtUtil.generateToken(entity.getUsername(), UserConstants.LOGIN_USER_ID, entity.getUserId(), UserConstants.ONE_DAY_LONG);

        //把token存入到Redis缓存中，以登录前缀常量+用户id作为这个缓存的key，这里的token存储要和使用账号密码登录的保持一致，否则可能会影响其他业务
        Cache cache = cacheManager.getCache(CacheConstants.R_PAN_CACHE_NAME);
        //以登录前缀常量+用户id作为这个缓存的key
        cache.put(UserConstants.USER_LOGIN_PREFIX + entity.getUserId(), accessToken);

        // 删除缓存中的验证码
        redisTemplate.delete(key);

        LoginVo vo = new LoginVo();
        vo.setBindEmail(true);
        vo.setToken(accessToken);
        vo.setQuestion(entity.getQuestion());
        return vo;
    }


    @Override
    public boolean resetQuestionAndAnswer(ResetQuestionAndAnswerPo resetQuestionAndAnswerPo) {
        // 密保答案的加密方式必须和注册的时候密保的加密方式一致，否则会导致使用密保重置密码的时候出现问题
        String encryptAnswer = PasswordUtil.encryptPassword(RPanConstants.ANSWER_SALT, resetQuestionAndAnswerPo.getAnswer());
        String question = resetQuestionAndAnswerPo.getQuestion();
        Long userId = UserIdUtil.get();
        UpdateWrapper<RPanUser> updateWrapper = new UpdateWrapper<>();
        updateWrapper.set("question", question).set("answer", encryptAnswer).eq("user_id", userId);
        // 第一个参数为null表示只会更新我们设置的字段
        int row = baseMapper.update(null, updateWrapper);
        if (row == 1){
            return true;
        }
        return false;
    }


    /********************************************************************
     * 重写Iservice中的一些方法  在重写方法中引入缓存
     */

    /**
     * 根据id进行删除
     * @param id
     * @return
     */
    @Override
    public boolean removeById(Serializable id) {
//        return super.removeById(id);
        return cacheService.removeById(id);
    }

    /**
     * 根据id进行批量删除
     * @param idList
     * @return
     */
    @Override
    public boolean removeByIds(Collection<? extends Serializable> idList) {
        throw new RPanBusinessException("注解实现的缓存不支持批量操作，请更换手动缓存");
        //因为这个注解的方式是不支持批量操作的，所以这里直接抛异常  建议去更换手动缓存
//        return super.removeByIds(idList);
    }

    /**
     * 根据id进行修改
     * @param entity
     * @return
     */
    @Override
    public boolean updateById(RPanUser entity) {
        return cacheService.updateById(entity.getUserId(), entity);
//        return super.updateById(entity);
    }

    /**
     * 根据id进行批量修改
     * @param entityList
     * @return
     */
    @Override
    public boolean updateBatchById(Collection<RPanUser> entityList) {
        throw new RPanBusinessException("注解实现的缓存不支持批量操作，请更换手动缓存");
        //因为这个注解的方式是不支持批量操作的，所以这里直接抛异常  建议去更换手动缓存
//        return super.updateBatchById(entityList);
    }

    /**
     * 根据id进行查询
     * @param id
     * @return
     */
    @Override
    public RPanUser getById(Serializable id) {
        return cacheService.getById(id);
//        return super.getById(id);
    }

    /**
     * 根据id集合进行批量查询
     * @param idList
     * @return
     */
    @Override
    public List<RPanUser> listByIds(Collection<? extends Serializable> idList) {
        throw new RPanBusinessException("注解实现的缓存不支持批量操作，请更换手动缓存");
        //因为这个注解的方式是不支持批量操作的，所以这里直接抛异常  建议去更换手动缓存
//        return super.listByIds(idList);
    }

    /********************************************************************************
     * 重写Iservice中的一些方法  在重写方法中引入缓存
     */


    /**
     * 获取用户根文件夹信息实体
     * @param userId
     * @return
     */
    private RPanUserFile getUserRootFileInfo(Long userId) {
        return iUserFileService.getUserRootFile(userId);
    }

    /**
     * 退出用户登录状态
     * @param changePasswordContext
     */
    private void exitLoginStatus(ChangePasswordContext changePasswordContext) {
        exit(changePasswordContext.getUserId());
    }

    /**
     * 修改新密码
     * @param changePasswordContext
     */
    private void doChangePassword(ChangePasswordContext changePasswordContext) {
        String newPassword = changePasswordContext.getNewPassword();
        RPanUser entity = changePasswordContext.getEntity();
        String salt = entity.getSalt();
        String encNewPassword = PasswordUtil.encryptPassword(salt, newPassword);
        entity.setPassword(encNewPassword);

        if (!updateById(entity)) {
            throw new RPanBusinessException("修改用户密码失败");
        }
    }

    /**
     * 校验用户的旧密码
     * 该步骤会查询并封装用户的实体信息到上线文对象中
     * @param changePasswordContext
     */
    private void checkOldPassword(ChangePasswordContext changePasswordContext) {
        Long userId = changePasswordContext.getUserId();
        //用于校验与数据库中存储的密码是否一致
        String oldPassword = changePasswordContext.getOldPassword();

        RPanUser entity = getById(userId);
        if (Objects.isNull(entity)){
            throw new RPanBusinessException("用户信息不存在");
        }
        changePasswordContext.setEntity(entity);
        String encOldPassword = PasswordUtil.encryptPassword(entity.getSalt(), oldPassword);
        String dbOldPassword = entity.getPassword();
        if (!Objects.equals(encOldPassword, dbOldPassword)) {
            throw new RPanBusinessException("旧密码不正确");
        }

    }


    /**
     * 校验用户信息并重置用户密码
     * @param resetPasswordContext
     */
    private void checkAndResetUserPassword(ResetPasswordContext resetPasswordContext) {
        String username = resetPasswordContext.getUsername();
        String password = resetPasswordContext.getPassword();
        RPanUser entity = getRPanUserByUsername(username);
        if (Objects.isNull(entity)) {
            throw new RPanBusinessException("用户信息不存在");
        }
        //入库的时候对密码进行加密
        String newDbPassword = PasswordUtil.encryptPassword(entity.getSalt(), password);
        entity.setPassword(newDbPassword);
        entity.setUpdateTime(new Date());
        //更新数据库中的密码信息
        if (!updateById(entity)) {
            throw new RPanBusinessException("重置用户密码失败");
        }

    }


    /**
     * 验证忘记密码的token是否有效
     * @param resetPasswordContext
     */
    private void checkForgetPasswordToken(ResetPasswordContext resetPasswordContext) {
        String token = resetPasswordContext.getToken();
        //解析token  获取到的是username  然后去比对username
        Object value = JwtUtil.analyzeToken(token, UserConstants.FORGET_USERNAME);
        if (Objects.isNull(value)) {
            throw new RPanBusinessException(ResponseCode.TOKEN_EXPIRE);
        }
        String tokenUsername = String.valueOf(value);
        if (!Objects.equals(tokenUsername, resetPasswordContext.getUsername())) {
            throw new RPanBusinessException("token错误");
        }
    }


    /**
     * 生成用户忘记密码 - 校验密保答案的临时token
     * token失效的时间为5分钟之后
     * @param checkAnswerContext
     * @return
     */
    private String generateCheckAnswerToken(CheckAnswerContext checkAnswerContext) {
        //这里是临时token 所有用两次getUsername来生成token不会影响这个数据库中存储的密码
        //key为：UserConstants.FORGET_USERNAME，value为：checkAnswerContext.getUsername()
        String token = JwtUtil.generateToken(checkAnswerContext.getUsername(), UserConstants.FORGET_USERNAME, checkAnswerContext.getUsername(), UserConstants.FIVE_MINUTES_LONG);
        return token;
    }


    /**
     * 生成并保存登陆之后的凭证
     * @param userLoginContext
     */
    private void generateAndSaveAccessToken(UserLoginContext userLoginContext) {
        RPanUser entity = userLoginContext.getEntity();

        //生成一个token  用户名作为主题 常量Key 用户ID 过期时间
        String accessToken = JwtUtil.generateToken(entity.getUsername(), UserConstants.LOGIN_USER_ID, entity.getUserId(), UserConstants.ONE_DAY_LONG);

        //把token存入到Redis缓存中
        Cache cache = cacheManager.getCache(CacheConstants.R_PAN_CACHE_NAME);
        //以登录前缀常量+用户id作为这个缓存的key
        cache.put(UserConstants.USER_LOGIN_PREFIX + entity.getUserId(), accessToken);

        userLoginContext.setAccessToken(accessToken);
    }

    /**
     * 校验用户名密码
     * @param userLoginContext
     */
    private void checkLoginInfo(UserLoginContext userLoginContext) {
        String username = userLoginContext.getUsername();
        String password = userLoginContext.getPassword();
        //先判断用户名是否存在
        RPanUser entity = getRPanUserByUsername(username);
        if (Objects.isNull(entity)) {
            throw new RPanBusinessException("用户名称不存在");
        }
        Boolean state = entity.getState();
        if (state){
            throw new RPanBusinessException("您的云盘账号已被冻结，无法登陆，如需解冻账号请联系网站负责人：" + UserConstants.WEBSITE_OWNER);
        }
        String salt = entity.getSalt();
        String encPassword = PasswordUtil.encryptPassword(salt, password);
        String dbPassword = entity.getPassword();
        if (!Objects.equals(encPassword, dbPassword)) {
            throw new RPanBusinessException("密码信息不正确");
        }
        userLoginContext.setEntity(entity);
    }

    /**
     * 通过用户名称获取用户实体信息
     * @param username
     * @return
     */
    private RPanUser getRPanUserByUsername(String username) {
        QueryWrapper queryWrapper = new QueryWrapper();
        queryWrapper.eq("username", username);
        return getOne(queryWrapper);
    }

    /**
     * 创建用户的根目录信息
     * @param userRegisterContext
     */
    private void createUserRootFolder(UserRegisterContext userRegisterContext) {
        CreateFolderContext createFolderContext = new CreateFolderContext();
        createFolderContext.setParentId(FileConstants.TOP_PARENT_ID);
        createFolderContext.setUserId(userRegisterContext.getEntity().getUserId());
        createFolderContext.setFolderName(FileConstants.ALL_FILE_CN_STR);
        iUserFileService.createFolder(createFolderContext);

    }

    /**
     * 实现注册用户的业务
     * 需要捕获数据库的唯一索引冲突异常，来实现全局用户名称唯一
     * @param userRegisterContext
     */
    private void doRegister(UserRegisterContext userRegisterContext) {
        RPanUser entity = userRegisterContext.getEntity();
        if (Objects.nonNull(entity)) {
            try {
                if (!save(entity)) {
                    throw new RPanBusinessException("用户注册失败");
                }
            } catch (DuplicateKeyException duplicateKeyException) {
                throw new RPanBusinessException("用户名已存在");
            }
            return;
        }
        throw new RPanBusinessException(ResponseCode.ERROR);
    }

    /**
     * 实体转化
     * 由上下文信息转化成用户实体，封装进上下文
     * @param userRegisterContext
     */
    private RPanUser assembleUserEntity(UserRegisterContext userRegisterContext) {
        RPanUser entity = userConverter.userRegisterContext2RPanUser(userRegisterContext);
        String salt = PasswordUtil.getSalt(),
                dbPassword = PasswordUtil.encryptPassword(salt, userRegisterContext.getPassword());
        entity.setUserId(IdUtil.get());
        entity.setSalt(salt);
        entity.setPassword(dbPassword);
        entity.setAnswer(PasswordUtil.encryptPassword(RPanConstants.ANSWER_SALT,entity.getAnswer()));
        entity.setCreateTime(new Date());
        entity.setUpdateTime(new Date());
        userRegisterContext.setEntity(entity);
        return entity;
    }
}




