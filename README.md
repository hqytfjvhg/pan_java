# r-pan

#### 介绍
个人分布式文件存储系统，可以作为一个简单的云盘来使用。支持 **文件秒传、断点续传** 、批量上传、批量下载、批量移动、 **文件分享** 以及大部分的在线预览功能。系统目前包括：文件模块、用户模块、分享模块、回收站四大模块。

#### 技术栈
SpringBoot + Mybatis-Plus + Mysql + Redis + RocketMQ + OSS + FastDFS + Vue3 
版本：SpringBoot 2.2.5.RELEASE  Mysql 8.0.27  Redis 5.0.14.1

#### 软件架构
后续补充
Vue3.2.38 + vue-router4.1.5 + pinia2.0.21 + element-plus2.2.17


#### 安装教程

1.  提前预装并且启动MySQL，修改server模块中的yaml文件中的数据库链接信息
2.  提前安装并且启动Redis，修改server模块中的yaml文件中的Redis连接信息
3.  通过执行sql文件夹中的rPanInit.sql文件初始化数据库
4.  在server服务的yaml文件中修改share-prefix中的ip（分享链接前缀）
5.  后端服务即可启动

#### 使用说明
后续补充
1.  xxxx
2.  xxxx
3.  xxxx

#### 参与贡献

1.  Fork 本仓库
2.  新建 Feat_xxx 分支
3.  提交代码
4.  新建 Pull Request

