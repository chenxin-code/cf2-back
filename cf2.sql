-- ============================================================
-- cf2.sql — cf2 数据库结构与初始数据
--
-- 共 19 张表，表名前缀统一为 cf2_：
--   - 18 张来自老项目的 cf 库，表结构与老库完全一致
--   - 1 张新增表 cf2_cdkey（CDKEY 生成与兑换记录，新项目新功能，老库没有）
-- 包含：19 张表的建表语句 + 种子数据（商品 21 条、公告 7 条、管理员 cx / 123456）
-- 不包含：本机测试账号「南部老6」及其仓库、点赞、占卜 / 刮刮乐 / 生财宝箱等测试数据，
--         导入后普通用户请到前端注册页自行注册。
--
-- 导入方式（会创建 cf2 库并建表；已存在的同名表会被覆盖重建）：
--   mysql -u root --default-character-set=utf8mb3 < cf2.sql
-- ============================================================

-- MySQL dump 10.13  Distrib 8.0.33, for Win64 (x86_64)
--
-- Host: localhost    Database: cf2
-- ------------------------------------------------------
-- Server version	8.0.33

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb3 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Current Database: `cf2`
--

CREATE DATABASE /*!32312 IF NOT EXISTS*/ `cf2` /*!40100 DEFAULT CHARACTER SET utf8mb3 */ /*!80016 DEFAULT ENCRYPTION='N' */;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb3 COMMENT='CDKEY生成与兑换记录表';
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb3 COMMENT='聊天室聊天消息表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cf2_depot`
--

DROP TABLE IF EXISTS `cf2_depot`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cf2_depot` (
  `id` smallint unsigned NOT NULL AUTO_INCREMENT,
  `userid` smallint NOT NULL,
  `username` varchar(50) NOT NULL,
  `cfdian` int NOT NULL DEFAULT '0' COMMENT '当前CF点',
  `count` smallint NOT NULL DEFAULT '0' COMMENT '武器总数',
  `juese_count` smallint NOT NULL DEFAULT '0' COMMENT '角色总数',
  `v_count` smallint NOT NULL DEFAULT '0' COMMENT 'V总数',
  `k_count` smallint NOT NULL DEFAULT '0' COMMENT 'K(王者)总数',
  `shenpanzhe` tinyint NOT NULL DEFAULT '0' COMMENT '审判者',
  `ling` tinyint NOT NULL DEFAULT '0' COMMENT '零',
  `fuchouzhe` tinyint NOT NULL DEFAULT '0' COMMENT '复仇者',
  `huoqilin` tinyint NOT NULL DEFAULT '0' COMMENT '火麒麟',
  `qilin` tinyint NOT NULL DEFAULT '0' COMMENT '麒麟',
  `wuying` tinyint NOT NULL DEFAULT '0' COMMENT '无影',
  `heiwushi` tinyint NOT NULL DEFAULT '0' COMMENT '黑武士',
  `wangzhezhixin` tinyint NOT NULL DEFAULT '0' COMMENT '王者之心',
  `leishen` tinyint NOT NULL DEFAULT '0' COMMENT '雷神',
  `heilong` tinyint NOT NULL DEFAULT '0' COMMENT '黑龙',
  `heiqishi` tinyint NOT NULL DEFAULT '0' COMMENT '黑骑士',
  `sishen` tinyint NOT NULL DEFAULT '0' COMMENT '死神',
  `qianbian` tinyint NOT NULL DEFAULT '0' COMMENT '千变',
  `meiguijingling` tinyint NOT NULL DEFAULT '0' COMMENT '玫瑰精灵',
  `wangzhezhipo` tinyint NOT NULL DEFAULT '0' COMMENT '王者之魄',
  `jinniuzuo` tinyint NOT NULL DEFAULT '0' COMMENT '金牛座',
  `tianxiezuo` tinyint NOT NULL DEFAULT '0' COMMENT '天蝎座',
  `anjin94` tinyint NOT NULL DEFAULT '0' COMMENT '暗金94',
  `anjing11` tinyint NOT NULL DEFAULT '0' COMMENT '暗金G11',
  `huangjinsl` tinyint NOT NULL DEFAULT '0' COMMENT '黄金SL',
  `tianlong` tinyint NOT NULL DEFAULT '0' COMMENT '天龙',
  `huimie` tinyint NOT NULL DEFAULT '0' COMMENT '毁灭',
  `jiguang` tinyint NOT NULL DEFAULT '0' COMMENT '极光',
  `wangzhezhili` tinyint NOT NULL DEFAULT '0' COMMENT '王者之力',
  `wangzhezhinu` tinyint NOT NULL DEFAULT '0' COMMENT '王者之怒',
  `lielong` tinyint NOT NULL DEFAULT '0' COMMENT '烈龙',
  `zhengfuzhe` tinyint NOT NULL DEFAULT '0' COMMENT '征服者',
  `panlong` tinyint NOT NULL DEFAULT '0' COMMENT '盘龙',
  `canglei` tinyint NOT NULL DEFAULT '0' COMMENT '苍雷',
  `xiuluo` tinyint NOT NULL DEFAULT '0' COMMENT '修罗',
  `wangzhezhihun` tinyint NOT NULL DEFAULT '0' COMMENT '王者之魂',
  `tianchengzuo` tinyint NOT NULL DEFAULT '0' COMMENT '天秤座',
  `tulong` tinyint NOT NULL DEFAULT '0' COMMENT '屠龙',
  `longxiao` tinyint NOT NULL DEFAULT '0' COMMENT '龙啸',
  `qingtian` tinyint NOT NULL DEFAULT '0' COMMENT '擎天',
  `qilinci` tinyint NOT NULL DEFAULT '0' COMMENT '麒麟刺',
  `longlin` tinyint NOT NULL DEFAULT '0' COMMENT '龙鳞',
  `anjinyingzhua` tinyint NOT NULL DEFAULT '0' COMMENT '暗金鹰爪',
  `jinzhuan` tinyint NOT NULL DEFAULT '0' COMMENT '金砖',
  `huangjinjinggun` tinyint NOT NULL DEFAULT '0' COMMENT '黄金警棍',
  `ganjiangmoye` tinyint NOT NULL DEFAULT '0' COMMENT '干将莫邪',
  `wuweizhimao` tinyint NOT NULL DEFAULT '0' COMMENT '无畏之矛',
  `shenhaijuqian` tinyint NOT NULL DEFAULT '0' COMMENT '深海巨钳',
  `qinggang` tinyint NOT NULL DEFAULT '0' COMMENT '清刚',
  `shenglizhiguang` tinyint NOT NULL DEFAULT '0' COMMENT '胜利之光',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb3;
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb3 COMMENT='点赞结果记录表';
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
  `depot_name` varchar(30) NOT NULL COMMENT '对应仓库里的字段名',
  `qb` smallint NOT NULL COMMENT '原价QB',
  `cfdian` mediumint NOT NULL COMMENT '原价CF点',
  `zhekou` tinyint NOT NULL COMMENT '当前折扣（10折/9折/8折）',
  `desc` longtext NOT NULL COMMENT '描述',
  `logo` varchar(150) NOT NULL DEFAULT '' COMMENT '图片',
  `number` tinyint unsigned NOT NULL COMMENT '库存量',
  PRIMARY KEY (`goodsid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb3;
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb3 COMMENT='购买信息记录表';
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb3;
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb3 COMMENT='充值记录表';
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb3 COMMENT='兑换记录表';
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb3 COMMENT='刮卡结果记录表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cf2_manager`
--

DROP TABLE IF EXISTS `cf2_manager`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cf2_manager` (
  `managerid` tinyint unsigned NOT NULL AUTO_INCREMENT,
  `managername` varchar(50) NOT NULL,
  `password` char(32) NOT NULL,
  PRIMARY KEY (`managerid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb3;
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb3 COMMENT='几个页面的右下角说明/告示/公告内容';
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb3;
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb3 COMMENT='购买记录表';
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb3 COMMENT='开箱结果记录表';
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
  `leijihuode_qb` mediumint NOT NULL DEFAULT '0' COMMENT '累计获得QB（点赞是获得QB的唯一渠道）',
  `dianzancount` mediumint NOT NULL DEFAULT '0' COMMENT '点赞次数',
  `lastdianzantime` int NOT NULL DEFAULT '0' COMMENT '上次点赞时间戳',
  `dianzanroot` tinyint NOT NULL DEFAULT '1' COMMENT '点赞权限',
  `chatroot` tinyint NOT NULL DEFAULT '1' COMMENT '聊天权限',
  `registertime` int NOT NULL COMMENT '注册时间戳',
  `head` varchar(60) NOT NULL DEFAULT '/Statics/head/moren.png' COMMENT '头像图片的路径',
  PRIMARY KEY (`userid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb3 COMMENT='用户信息表';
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb3;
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb3 COMMENT='翻牌结果记录表';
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb3 COMMENT='购买记录表';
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
-- 初始数据（商品 / 公告 / 管理员；不含测试账号数据）
-- ----------------------------

--
-- Dumping data for table `cf2_goods`
--

LOCK TABLES `cf2_goods` WRITE;
/*!40000 ALTER TABLE `cf2_goods` DISABLE KEYS */;
INSERT INTO `cf2_goods` VALUES (1,'审判者（永久）','shenpanzhe',408,40800,10,'角色特点：①应急攻击②暗影利刃③灵魂武者④挑战模式移动增加⑤经验增加200%⑥同房间玩家经验值增加30%⑦同房间玩家GP增加20%','/Statics/image/shop_image/shenpanzhe.png',2),(2,'零（永久）','ling',408,40800,10,'情报部队培养的特殊要员，拥有几乎无敌的战斗能力，传奇故事在全世界佣兵之间广为流传','/Statics/image/shop_image/ling.png',2),(3,'火麒麟（永久）','huoqilin',888,88800,10,'整个枪身与火麒麟完美相融，是勇士不可或缺的神器，极具收藏价值','/Statics/image/shop_image/huoqilin.png',2),(4,'麒麟（永久）','qilin',688,68800,10,'整个枪身装备了麒麟的装甲，同时前端加装了锋利的麒麟刺，是一把外观与性能并重的武器','/Statics/image/shop_image/qilin.png',2),(5,'无影（永久）','wuying',888,88800,10,'银色的枪身闪耀着点点寒光，如受风神加护的利刃，静待着猎物的到来','/Statics/image/shop_image/wuying.png',2),(6,'黑武士（永久）','heiwushi',888,88800,10,'增加了野兽样式，霸气威武','/Statics/image/shop_image/heiwushi.png',2),(7,'雷神（永久）','leishen',888,88800,10,'整个枪身有蓝色的闪电环绕，犹如雷神下凡一般，摧毁一切与之对抗的敌人','/Statics/image/shop_image/leishen.png',2),(8,'黑龙（永久）','heilong',888,88800,10,'整个枪身与一条黑龙完美相融，具有极高的战斗属性','/Statics/image/shop_image/heilong.png',2),(9,'黑骑士（永久）','heiqishi',888,88800,10,'冷酷的黑色盔甲，若隐若现的红色微光，如黑夜中的骑士一般静静的等待出征','/Statics/image/shop_image/heiqishi.png',2),(10,'死神（永久）','sishen',888,88800,10,'此枪一出，犹如冥界死神降临，横扫一切战场敌人','/Statics/image/shop_image/sishen.png',3),(11,'玫瑰精灵（永久）','meiguijingling',468,46800,10,'枪身上跃动的玫瑰精灵会为战士们带来胜利的祝福','/Statics/image/shop_image/meiguijingling.png',3),(12,'天龙（永久）','tianlong',688,68800,10,'整个枪身被一条飞翔的银龙缠绕，同时龙的头部成为了狙击的瞄准镜，整个武器与银龙图案完美相融，极具收藏价值','/Statics/image/shop_image/tianlong.png',3),(13,'毁灭（永久）','huimie',888,88800,10,'暗黑与深红相间的枪身预示着毁灭一切的力量','/Statics/image/shop_image/huimie.png',1),(14,'极光（永久）','jiguang',888,88800,10,'基本构造相同，但外型改造成了鲨鱼流线感觉','/Statics/image/shop_image/jiguang.png',1),(15,'烈龙（永久）','lielong',488,48800,10,'枪身被一只飞翔的银龙缠绕，超大的携弹量，霸气的外观，绝对是收藏的不二选择','/Statics/image/shop_image/lielong.png',3),(16,'盘龙（永久）','panlong',488,48800,10,'枪身盘绕着一条闪耀的银龙，是一把性能与外观并重的武器','/Statics/image/shop_image/panlong.png',3),(17,'苍雷（永久）','canglei',258,25800,10,'第一把专为挑战模式设计的武器','/Statics/image/shop_image/canglei.png',6),(18,'修罗（永久）','xiuluo',408,40800,10,'如墨般沉郁的枪身中跃动着血色的修罗魂，它每一次出现都将用它的子弹和利刃惩罚敌人','/Statics/image/shop_image/xiuluo.png',4),(19,'屠龙（永久）','tulong',498,49800,10,'暗金色的龙骨刀身，鲜红的龙爪握把，这是屠龙勇者的神兵','/Statics/image/shop_image/tulong.png',3),(20,'龙啸（永久）','longxiao',498,49800,10,'传说中盘古创造世界所使用的神器，拥有开天辟地的神力','/Statics/image/shop_image/longxiao.png',2),(21,'擎天（永久）','qingtian',498,49800,10,'一共结合十余种致命武器于一身，传说是威力惊人胜过任何武器十倍的杀人利器','/Statics/image/shop_image/qingtian.png',1);
/*!40000 ALTER TABLE `cf2_goods` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Dumping data for table `cf2_notice`
--

LOCK TABLES `cf2_notice` WRITE;
/*!40000 ALTER TABLE `cf2_notice` DISABLE KEYS */;
INSERT INTO `cf2_notice` VALUES (1,'首页公告：①本网站数据与CF游戏数据毫无关系，玩家请自慰②点赞是获取QB的唯一渠道③首次点赞必得100QB，以后每次点赞随机获得10~100QB④每分钟只能点赞1次⑤QB属于虚拟货币，可用于在游戏商城消费或参与活动⑥K代表王者（王者可通过刮刮乐活动获得）'),(2,'占卜活动说明：①警告示语表示该神器必出现在3张卡牌中之一②因作者水平有限，期限道具及其分解CF点和发送仓库功能暂不能实现，改为直接获得卡牌对应CF点③概率1/3？你太天真了！'),(3,'刮刮乐活动说明：①刮卡有几率获得积分或对应神器②凭积分也可兑换相应的神器③良心活动，保底充值CF点，所以绝对不亏！④王者是个坑！请慎入！'),(4,'生财宝箱活动说明：①开启生财宝箱可随机获得指定的CF点②中奖次数泛指获得66600CF点或88800CF点的次数③保底1000CF点，绝对不亏的抽奖活动！'),(5,'商城告示：①不定期限量打8,9折促销②库存有限，不定期对已下架的商品进货'),(6,'站长公告：欢迎来到首页！'),(7,'聊天室说明：①点击用户头像可以查看对应的游戏仓库②站长（会有特殊标记）也会进入聊天室');
/*!40000 ALTER TABLE `cf2_notice` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Dumping data for table `cf2_manager`
--

LOCK TABLES `cf2_manager` WRITE;
/*!40000 ALTER TABLE `cf2_manager` DISABLE KEYS */;
INSERT INTO `cf2_manager` VALUES (1,'cx','6dde605861d31846e92ba5460b8f533d');
/*!40000 ALTER TABLE `cf2_manager` ENABLE KEYS */;
UNLOCK TABLES;
