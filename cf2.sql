-- ============================================================
-- cf2.sql — cf2 数据库结构与初始数据
--
-- 共 21 张表，表名前缀统一为 cf2_：
--   - 17 张来自老项目的 cf 库（原老库的管理员表不再使用、已删除：后台只有站长一个人使用，
--     登录不需要账号，密码改在 application.yml 的 cf.admin-password 里配置），其中：
--       · cf2_depot 重设计为游戏仓库表：一个用户的一种武器占一行（userid / item / count），不再固定 43 个武器列；
--         原 cf2_depot.cfdian 挪到了 cf2_user.cfdian
--       · cf2_goods 去掉了 depot_name 列（商品名称不再受仓库限制，购买后按商品名称原样发放），logo 加宽为 varchar(500) 存图片链接，
--         grade 存商品品级（普通 / 英雄 / 王者 / 传说，默认英雄，后台商品页可修改）
--   - 4 张新项目新增表（老库没有）：
--       · cf2_cdkey（CDKEY 生成与兑换记录）
--       · cf2_lunhui / cf2_lunhui_goumai / cf2_lunhui_choujiang（轮回抽奖用户数据、购买记录、中奖记录）
-- 包含：21 张表的建表语句 + 种子数据（公告 8 条；商品表 cf2_goods 初始为空，请在后台「商品信息」页自行添加）
-- 不包含：本机测试账号「南部老6」及其仓库、点赞、占卜 / 刮刮乐 / 生财宝箱 / 轮回抽奖等测试数据，
--         导入后普通用户请到前端注册页自行注册（注册时会自动在 cf2_zhanbu / cf2_guaguale / cf2_shengcaibaoxiang / cf2_lunhui 里建好个人数据行）。
--
-- 导入方式（会创建 cf2 库并建表；已存在的同名表会被覆盖重建）：
--   mysql -u root --default-character-set=utf8mb4 < cf2.sql
-- ============================================================

-- MySQL dump 10.13  Distrib 8.0.33, for Win64 (x86_64)
--
-- Host: localhost    Database: cf2
-- ------------------------------------------------------
-- Server version	8.0.33

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Current Database: `cf2`
--

CREATE DATABASE /*!32312 IF NOT EXISTS*/ `cf2` /*!40100 DEFAULT CHARACTER SET utf8mb4 */ /*!80016 DEFAULT ENCRYPTION='N' */;

USE `cf2`;

--
-- Table structure for table `cf2_cdkey`
--

DROP TABLE IF EXISTS `cf2_cdkey`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cf2_cdkey` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `cdkey` varchar(19) NOT NULL COMMENT 'CDKEY字符串（XXXX-XXXX-XXXX-XXXX）',
  `qb` smallint NOT NULL COMMENT '面额（QB，100~1000的整百数）',
  `generatetime` int unsigned NOT NULL COMMENT '生成时间戳',
  `userid` smallint DEFAULT NULL COMMENT '兑换用户ID（NULL表示还未被兑换）',
  `username` varchar(50) DEFAULT NULL COMMENT '兑换用户名',
  `redeemtime` int unsigned DEFAULT NULL COMMENT '兑换时间戳（NULL表示还未被兑换）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_cdkey` (`cdkey`),
  KEY `idx_redeemtime` (`redeemtime`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='CDKEY生成与兑换记录表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cf2_chat`
--

DROP TABLE IF EXISTS `cf2_chat`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cf2_chat` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `userid` smallint NOT NULL COMMENT 'userid为-1代表是站长所发聊天消息',
  `message` text NOT NULL COMMENT '聊天消息内容',
  `sendtime` int unsigned NOT NULL COMMENT '发送聊天消息时间戳',
  `is_zhanzhang` tinyint NOT NULL DEFAULT '0' COMMENT '是否为站长发的聊天消息（默认为0代表否  1代表是）',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='聊天室聊天消息表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cf2_depot`
--

DROP TABLE IF EXISTS `cf2_depot`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cf2_depot` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `userid` smallint unsigned NOT NULL COMMENT '用户ID（对应 cf2_user.userid）',
  `item` varchar(50) NOT NULL COMMENT '武器名称（商城购买就是商品名称，活动奖品如“沙鹰-修罗”）',
  `count` int NOT NULL DEFAULT '0' COMMENT '拥有数量',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_userid_item` (`userid`,`item`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='游戏仓库武器表（一个用户的一种武器占一行）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cf2_dianzan`
--

DROP TABLE IF EXISTS `cf2_dianzan`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cf2_dianzan` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `userid` smallint NOT NULL,
  `username` varchar(50) NOT NULL,
  `dianzan` varchar(50) NOT NULL COMMENT '点赞结果',
  `dianzantime` int NOT NULL COMMENT '点赞时间戳',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='点赞结果记录表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cf2_goods`
--

DROP TABLE IF EXISTS `cf2_goods`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cf2_goods` (
  `goodsid` tinyint unsigned NOT NULL AUTO_INCREMENT,
  `goodsname` varchar(30) NOT NULL,
  `qb` smallint NOT NULL COMMENT '原价QB',
  `cfdian` mediumint NOT NULL COMMENT '原价CF点',
  `zhekou` tinyint NOT NULL COMMENT '当前折扣（10折/9折/8折）',
  `desc` longtext NOT NULL COMMENT '描述',
  `logo` varchar(500) NOT NULL DEFAULT '' COMMENT '图片链接',
  `number` tinyint unsigned NOT NULL COMMENT '库存量',
  `grade` varchar(10) NOT NULL DEFAULT '英雄' COMMENT '品级（普通/英雄/王者/传说）',
  PRIMARY KEY (`goodsid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cf2_goods_buy`
--

DROP TABLE IF EXISTS `cf2_goods_buy`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cf2_goods_buy` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `userid` smallint NOT NULL,
  `username` varchar(50) NOT NULL,
  `buy` varchar(50) NOT NULL COMMENT '购买信息',
  `buytime` int unsigned NOT NULL COMMENT '购买时间戳',
  `zhekou` varchar(5) NOT NULL COMMENT '购买时的折扣（-/9折/8折）',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='购买信息记录表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cf2_guaguale`
--

DROP TABLE IF EXISTS `cf2_guaguale`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cf2_guaguale` (
  `userid` smallint unsigned NOT NULL AUTO_INCREMENT,
  `username` varchar(50) NOT NULL,
  `jifen` smallint NOT NULL DEFAULT '0' COMMENT '当前积分',
  `guaguaka` smallint NOT NULL DEFAULT '0' COMMENT '当前刮刮卡数量',
  `guaka_count` smallint NOT NULL DEFAULT '0' COMMENT '当前刮卡次数',
  `pay` smallint NOT NULL DEFAULT '0' COMMENT '刮刮乐活动一共花费QB',
  PRIMARY KEY (`userid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cf2_guaguale_chongzhi`
--

DROP TABLE IF EXISTS `cf2_guaguale_chongzhi`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cf2_guaguale_chongzhi` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `userid` smallint NOT NULL,
  `username` varchar(50) NOT NULL,
  `chongzhi1` varchar(50) NOT NULL COMMENT '花费QB充值CF点',
  `chongzhi2` varchar(50) NOT NULL COMMENT '赠送刮刮卡',
  `chongzhitime` int NOT NULL COMMENT '充值时间戳',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='充值记录表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cf2_guaguale_duihuan`
--

DROP TABLE IF EXISTS `cf2_guaguale_duihuan`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cf2_guaguale_duihuan` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `userid` smallint NOT NULL,
  `username` varchar(50) NOT NULL,
  `duihuan` varchar(50) NOT NULL COMMENT '兑换信息',
  `duihuantime` int NOT NULL COMMENT '兑换时间戳',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='兑换记录表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cf2_guaguale_guaka`
--

DROP TABLE IF EXISTS `cf2_guaguale_guaka`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cf2_guaguale_guaka` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `userid` smallint NOT NULL,
  `username` varchar(50) NOT NULL,
  `guaka` varchar(50) NOT NULL COMMENT '刮卡结果',
  `guakatime` int NOT NULL COMMENT '刮卡时间戳',
  `guakaobj` varchar(50) NOT NULL COMMENT '刮卡对象',
  `is_gonggao` tinyint NOT NULL DEFAULT '0' COMMENT '刮卡结果是否公告(默认小奖为0不公告,大奖为1要公告)',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='刮卡结果记录表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cf2_lunhui`
--

DROP TABLE IF EXISTS `cf2_lunhui`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cf2_lunhui` (
  `userid` smallint unsigned NOT NULL,
  `username` varchar(50) NOT NULL,
  `yaoshi` int NOT NULL DEFAULT '0' COMMENT '当前钥匙数量',
  `spend` int NOT NULL DEFAULT '0' COMMENT '轮回抽奖活动一共消费QB',
  `pick1` varchar(20) NOT NULL DEFAULT '' COMMENT '自选格1（王者武器）选中的奖品ID，空表示未选',
  `pick2` varchar(20) NOT NULL DEFAULT '' COMMENT '自选格2（传说武器）选中的奖品ID，空表示未选',
  `drawn` varchar(255) NOT NULL DEFAULT '' COMMENT '本轮已抽中的格子ID（英文逗号分隔）',
  `draw_count` tinyint NOT NULL DEFAULT '0' COMMENT '本轮已抽次数（满16次可开启新一轮）',
  PRIMARY KEY (`userid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='轮回抽奖用户数据表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cf2_lunhui_choujiang`
--

DROP TABLE IF EXISTS `cf2_lunhui_choujiang`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cf2_lunhui_choujiang` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `userid` smallint NOT NULL,
  `username` varchar(50) NOT NULL,
  `prize` varchar(50) NOT NULL COMMENT '抽中的奖品名称',
  `cost` int NOT NULL COMMENT '本抽消耗钥匙数量',
  `choujiangtime` int NOT NULL COMMENT '抽奖时间戳',
  `is_gonggao` tinyint NOT NULL DEFAULT '0' COMMENT '抽奖结果是否公告(默认普通奖品为0不公告,抽中王者武器或传说武器为1要公告)',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='轮回抽奖中奖记录表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cf2_lunhui_goumai`
--

DROP TABLE IF EXISTS `cf2_lunhui_goumai`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cf2_lunhui_goumai` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `userid` smallint NOT NULL,
  `username` varchar(50) NOT NULL,
  `goumai` varchar(50) NOT NULL COMMENT '消费QB购买钥匙',
  `goumaitime` int NOT NULL COMMENT '购买时间戳',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='轮回抽奖购买记录表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cf2_notice`
--

DROP TABLE IF EXISTS `cf2_notice`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cf2_notice` (
  `noticeid` tinyint unsigned NOT NULL AUTO_INCREMENT,
  `content` text NOT NULL COMMENT '内容',
  PRIMARY KEY (`noticeid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='几个页面的右下角说明/告示/公告内容';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cf2_shengcaibaoxiang`
--

DROP TABLE IF EXISTS `cf2_shengcaibaoxiang`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cf2_shengcaibaoxiang` (
  `userid` smallint unsigned NOT NULL AUTO_INCREMENT,
  `username` varchar(50) NOT NULL,
  `yaoshi` smallint NOT NULL DEFAULT '0' COMMENT '当前钥匙数量',
  `zhongjiang_count` smallint NOT NULL DEFAULT '0' COMMENT '中奖次数（获得66600CF点或88800CF点的次数）',
  `kaixiang_count` smallint NOT NULL DEFAULT '0' COMMENT '当前开箱次数',
  `spend` smallint NOT NULL DEFAULT '0' COMMENT '生财宝箱活动一共消费QB',
  `leijihuode_cfdian` mediumint NOT NULL DEFAULT '0' COMMENT '累计开箱获得的CF点',
  PRIMARY KEY (`userid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cf2_shengcaibaoxiang_goumai`
--

DROP TABLE IF EXISTS `cf2_shengcaibaoxiang_goumai`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cf2_shengcaibaoxiang_goumai` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `userid` smallint NOT NULL,
  `username` varchar(50) NOT NULL,
  `goumai` varchar(50) NOT NULL COMMENT '消费QB购买钥匙',
  `goumaitime` int NOT NULL COMMENT '购买时间戳',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='购买记录表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cf2_shengcaibaoxiang_kaixiang`
--

DROP TABLE IF EXISTS `cf2_shengcaibaoxiang_kaixiang`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cf2_shengcaibaoxiang_kaixiang` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `userid` smallint NOT NULL,
  `username` varchar(50) NOT NULL,
  `kaixiang` varchar(50) NOT NULL COMMENT '开箱结果',
  `kaixiangtime` int NOT NULL COMMENT '开箱时间戳',
  `is_gonggao` tinyint NOT NULL DEFAULT '0' COMMENT '开箱结果是否公告(默认获得小额CF点为0不公告,获得66600CF点或88800CF点为1要公告)',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='开箱结果记录表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cf2_user`
--

DROP TABLE IF EXISTS `cf2_user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cf2_user` (
  `userid` smallint unsigned NOT NULL AUTO_INCREMENT,
  `username` varchar(50) NOT NULL,
  `password` char(32) NOT NULL,
  `showpassword` varchar(30) NOT NULL COMMENT '用户登录密码（后台查看）',
  `loginroot` tinyint NOT NULL DEFAULT '1' COMMENT '登录权限',
  `qb` mediumint NOT NULL DEFAULT '0' COMMENT '当前QB',
  `cfdian` int NOT NULL DEFAULT '0' COMMENT '当前CF点',
  `leijihuode_qb` mediumint NOT NULL DEFAULT '0' COMMENT '累计获得QB',
  `dianzancount` mediumint NOT NULL DEFAULT '0' COMMENT '点赞次数',
  `lastdianzantime` int NOT NULL DEFAULT '0' COMMENT '上次点赞时间戳',
  `dianzanroot` tinyint NOT NULL DEFAULT '1' COMMENT '点赞权限',
  `chatroot` tinyint NOT NULL DEFAULT '1' COMMENT '聊天权限',
  `registertime` int NOT NULL COMMENT '注册时间戳',
  `head` varchar(60) NOT NULL DEFAULT '/Statics/head/moren.png' COMMENT '头像图片的路径',
  PRIMARY KEY (`userid`),
  UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户信息表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cf2_zhanbu`
--

DROP TABLE IF EXISTS `cf2_zhanbu`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cf2_zhanbu` (
  `userid` smallint unsigned NOT NULL AUTO_INCREMENT,
  `username` varchar(50) NOT NULL,
  `zhanbuqiu` smallint NOT NULL DEFAULT '0' COMMENT '当前占卜球数量',
  `zhongjiang_count` smallint NOT NULL DEFAULT '0' COMMENT '中奖次数',
  `fanpai_count` smallint NOT NULL DEFAULT '0' COMMENT '翻牌次数',
  `cost` smallint NOT NULL DEFAULT '0' COMMENT '占卜活动一共消费QB',
  PRIMARY KEY (`userid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cf2_zhanbu_fanpai`
--

DROP TABLE IF EXISTS `cf2_zhanbu_fanpai`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cf2_zhanbu_fanpai` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `userid` smallint NOT NULL,
  `username` varchar(50) NOT NULL,
  `fanpai` varchar(50) NOT NULL COMMENT '翻牌结果',
  `fanpaitime` int NOT NULL COMMENT '翻牌时间戳',
  `fanpaiobj` varchar(4) NOT NULL COMMENT '翻牌对象（卡牌1,卡牌2,卡牌3）',
  `fanpaimubiao` varchar(30) NOT NULL COMMENT '翻牌目标(警告出现的是什么V)',
  `is_gonggao` tinyint NOT NULL DEFAULT '0' COMMENT '翻牌结果是否公告(默认小奖为0不公告,中V为1要公告)',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='翻牌结果记录表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cf2_zhanbu_goumai`
--

DROP TABLE IF EXISTS `cf2_zhanbu_goumai`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cf2_zhanbu_goumai` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `userid` smallint NOT NULL,
  `username` varchar(50) NOT NULL,
  `goumai` varchar(50) NOT NULL COMMENT '消费QB购买占卜球',
  `goumaitime` int NOT NULL COMMENT '购买时间戳',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='购买记录表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-20  1:48:27

-- ----------------------------
-- 初始数据（公告；商品表 cf2_goods 初始为空，不含测试账号数据）
-- ----------------------------

--
-- Dumping data for table `cf2_notice`
--

LOCK TABLES `cf2_notice` WRITE;
/*!40000 ALTER TABLE `cf2_notice` DISABLE KEYS */;
INSERT INTO `cf2_notice` VALUES (1,'首页公告：① 本网站数据与CF游戏数据毫无关系，玩家请自慰 ② 通过点赞或cdkey兑换可以获取QB ③ 首次点赞必得100QB，以后每次点赞随机获得10~100QB ④ 每分钟只能点赞1次 ⑤ QB属于虚拟货币，可用于在游戏商城消费或参与活动'),(2,'占卜活动说明：① 警告示语表示该神器必出现在3张卡牌中之一 ② 概率1/3？你太天真了！'),(3,'刮刮乐活动说明：① 刮卡有几率获得积分或对应神器 ② 凭积分也可兑换相应的神器 ③ 良心活动，保底充值CF点，所以绝对不亏！④ 传说是个坑！请慎入！'),(4,'生财宝箱活动说明：① 开启生财宝箱可随机获得指定的CF点 ② 中奖次数泛指获得66600CF点或88800CF点的次数 ③ 保底1000CF点，绝对不亏的抽奖活动！'),(5,'商城告示：① 不定期限量打8,9折促销 ② 库存有限，不定期对已下架的商品进货 ③ 用QB购买不划算哦~'),(6,'站长公告：欢迎来到首页！'),(7,'聊天室说明：① 点击其它用户头像可以查看对应的游戏仓库 ② 站长（会有特殊标记）也会进入聊天室'),(8,'轮回抽奖活动说明：① 外圈16个奖品格，抽中的奖品立即出池不会重复，16格全部抽完可开启新一轮 ② 两个自选格开抽前必须先选好武器，该格中奖概率固定，选哪把都不影响概率 ③ 每抽消耗钥匙数量依次为：2、2、4、6、12、18、26、42、68、88、112、158、198、266、326、400把（参考CF通行证轮回档位，全清共1728把） ④ 10QB可购买1把钥匙，100QB可购买11把（多送1把） ⑤ 抽中的武器自动存入游戏仓库，CF点直接充入账户 ⑥ 抽中传说武器或王者武器会进入中奖公告！');
/*!40000 ALTER TABLE `cf2_notice` ENABLE KEYS */;
UNLOCK TABLES;
