# cf2-back — CF 练手项目后端（Java / Spring Boot）

这是把老 PHP 项目（`D:/php/cf`）重做成前后端分离之后的**后端接口服务**。
只负责提供 JSON 接口，不再输出 HTML 页面；页面全部由前端工程 `D:/web/cf2-front` 负责。

- 技术栈：**Spring Boot 2.7.10 + Java 8 + Spring JDBC（NamedParameterJdbcTemplate）**
- 数据库：**本机 MySQL 80 的 `cf2` 库（由老库 `cf` 复制而来，老表统一 `cf2_` 前缀，其中原老库的管理员表已删除（后台只有站长一人，登录密码改在 `application.yml` 的 `cf.admin-password` 配置）；`cf2_depot` 重新设计为游戏仓库表（userid + item + count，一个用户的一种武器占一行，不再固定 43 个武器列），`cf2_goods` 去掉了 `depot_name` 列（商品名称不再受仓库限制，购买后按商品名称原样发到仓库），`cf2_user` 新增 `cfdian` 列存当前 CF点，`cf2_goods.logo` 加宽为 varchar(500) 存图片链接；另新增 4 张表：`cf2_cdkey` 存 CDKEY 生成与兑换记录，`cf2_lunhui`、`cf2_lunhui_goumai`、`cf2_lunhui_choujiang` 存轮回抽奖的用户数据、购买记录和中奖记录）**
- 端口：**8081**（老 PHP 项目用的是 8080，两个可以同时开，互不影响）
- 代码里写了大量中文注释，适合 Java 萌新边看边学

---

## 一、目录结构

```
cf2-back/
├─ pom.xml                         Maven 工程描述（相当于前端的 package.json）
├─ cf2.sql                         数据库结构与初始数据（公告种子数据，商品表为空，不含测试账号数据）
├─ src/main/resources/
│   └─ application.yml             配置文件：端口、数据库账号密码、上传目录、后台登录密码等
└─ src/main/java/com/cf/
   ├─ Cf2BackApplication.java      Spring Boot 启动类（main 方法在这里）
   ├─ common/                      通用工具类
   │   ├─ Result.java              统一返回结构 {code, message, data}
   │   ├─ PageResult.java          分页返回结构 {list, total, page, pageSize, totalPages}
   │   ├─ BizException.java        业务异常（抛出后由全局处理器转成 code=1 的 JSON）
   │   ├─ GlobalExceptionHandler.java  全局异常处理（@RestControllerAdvice）
   │   ├─ ParamUtil.java           参数取值小工具（str / intVal / hasText / isEmpty ...）
   │   ├─ Md5Util.java             MD5 加密（与老 PHP 项目的密码规则完全一致）
   │   ├─ TimeUtil.java            Unix 时间戳（秒）工具
   │   ├─ SqlWhere.java            动态拼接 WHERE 条件的小工具（全部用 :参数 防止注入）
   │   ├─ DbHelper.java            数据库小工具（取时间戳列等）
   │   ├─ BadWords.java            聊天敏感词过滤 + 敏感词库
   │   ├─ SessionConst.java        Session 里用到的 key 常量
   │   ├─ LoginUser.java           登录用户信息（存 Session）
   │   └─ SessionUtil.java         从 Session 取当前登录用户的工具
   ├─ config/
   │   ├─ AuthInterceptor.java     登录拦截器（未登录统一返回 code=401）
   │   └─ WebConfig.java           注册拦截器、放行路径、跨域、静态文件映射
   ├─ controller/                  ★ 接口层：只负责收参数、调 Service、包 Result
   │   ├─ AuthController.java      登录 / 注册 / 改密码 / 上传头像
   │   ├─ UserController.java      首页 / 点赞 / 统计 / 仓库
   │   ├─ ChatController.java      聊天室
   │   ├─ ShopController.java      商城
   │   ├─ ZhanbuController.java    占卜翻牌
   │   ├─ GuagualeController.java  刮刮乐
   │   ├─ BaoxiangController.java  生财宝箱
   │   ├─ LunhuiController.java   轮回抽奖
   │   ├─ CdkeyController.java     前台 CDKEY 兑换 QB
   │   ├─ AdminAuthController.java     后台登录 / 注销 / 当前管理员
   │   ├─ AdminDashboardController.java 后台首页统计
   │   ├─ AdminUserController.java     后台：用户、仓库、四个活动的用户数据
   │   ├─ AdminGoodsController.java    后台：商品增删改查、折扣、进货
   │   ├─ AdminCdkeyController.java    后台：生成 CDKEY
   │   ├─ AdminRecordController.java   后台：13 种记录查询
   │   ├─ AdminChatController.java     后台：聊天室管理
   │   └─ AdminNoticeController.java   后台：公告管理
   └─ service/                     ★ 业务层：所有业务规则、数据库读写在里面
       ├─ AuthService.java         注册、登录、改密码、头像裁剪缩略图、管理员登录
       ├─ UserService.java         首页数据、点赞、仓库、统计
       ├─ ChatService.java         聊天室拉消息、发消息
       ├─ ShopService.java         商城购买（QB 或 CF点，带折扣）
       ├─ ZhanbuService.java       占卜：买球、翻牌（中奖发仓库/CF点）
       ├─ GuagualeService.java     刮刮乐：充值、刮卡、积分兑换
       ├─ BaoxiangService.java     生财宝箱：买钥匙、开箱
       ├─ LunhuiService.java      轮回抽奖：买钥匙、自选武器、按权重抽奖（武器入仓库、CF点直充账户）、开启新一轮、中奖公告
       ├─ CdkeyService.java        CDKEY：后台生成（并发站长聊天室）、前台凭码兑换 QB
       ├─ AdminUserService.java    后台用户/仓库/活动数据查询、权限开关
       ├─ AdminGoodsService.java   后台商品增删改查、折扣、进货
       ├─ AdminRecordService.java  后台 13 种记录的分页筛选查询
       ├─ AdminNoticeService.java  后台公告修改
       └─ AdminDashboardService.java 后台首页统计
```

---

## 二、运行前准备

1. **本机 MySQL 80 已启动**（Windows 服务名 `MySQL80`），账号 `root`、空密码，库名 `cf2`（由老库 `cf` 复制并改为 `cf2_` 表名前缀）。
   - 数据库连接配置在 `src/main/resources/application.yml` 的 `spring.datasource` 下面，账号密码不一样就改那里。
   - 还没有 `cf2` 库（比如换了一台电脑）时，导入根目录的 `cf2.sql` 即可一键建库：21 张表（17 张老表 + `cf2_cdkey` + 轮回抽奖 3 张表 `cf2_lunhui` / `cf2_lunhui_goumai` / `cf2_lunhui_choujiang`）+ 公告种子数据（商品表 `cf2_goods` 初始为空，由后台「商品信息」页添加），不含普通测试账号数据。
     ```bash
     cd D:/web/cf2-back
     "C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe" -u root --default-character-set=utf8mb3 < cf2.sql
     ```
     - **已有旧版 `cf2` 库升级**：旧库没有 `cf2_goods.grade`（品级）列，部署新版后端前需要先执行 `ALTER TABLE cf2_goods ADD COLUMN grade varchar(10) NOT NULL DEFAULT '英雄' COMMENT '品级（普通/英雄/王者/传说）' AFTER number;`，再按活动规则回填已有商品品级（普通：`毛瑟-天秤座`、`M240B-苍雷`；传说：`传说幽瞳`及轮回传说武器组；王者：轮回王者武器组；其余保持默认 `英雄`）；全新导入 `cf2.sql` 的库已包含该列，不需要执行。
2. **JDK 8**：`D:/Java/jdk1.8.0_191`
3. **Maven 3.8.8**：`D:/apache-maven-3.8.8`
4. 依赖已经在本地 Maven 仓库（`C:/Users/54027/.m2/repository`）里缓存好了，第一次构建即使断网也能用离线方式跑。

> ⚠️ 本机 Maven 的 `conf/settings.xml` 里把 localRepository 指到了 `D:/apache-maven-3.8.8/localRepository`（是空的），
> 所以下面的命令都加了 `-Dmaven.repo.local=C:/Users/54027/.m2/repository` 来指定真正有缓存的仓库目录。
> 如果换一台电脑 / 换一个仓库，把这段去掉就是默认的 `~/.m2/repository`。

---

## 三、启动方式

### 方式 A：直接跑打好的 jar（最快）

```bash
cd D:/web/cf2-back
"D:/Java/jdk1.8.0_191/bin/java" -Dfile.encoding=UTF-8 -jar target/cf2-back-1.0.0.jar
```

看到 `Tomcat started on port(s): 8081` 就启动成功了。
浏览器访问 <http://127.0.0.1:8081/api/auth/me> 应该能看到 `{"code":401,...}` 的 JSON（说明后端已启动、登录拦截器已生效）。

### 方式 B：用 Maven 重新构建并运行

```bash
cd D:/web/cf2-back
JAVA_HOME=D:/Java/jdk1.8.0_191 D:/apache-maven-3.8.8/bin/mvn \
  -Dmaven.repo.local=C:/Users/54027/.m2/repository -DskipTests package

# 构建完再执行方式 A 的命令；或者直接：
JAVA_HOME=D:/Java/jdk1.8.0_191 D:/apache-maven-3.8.8/bin/mvn \
  -Dmaven.repo.local=C:/Users/54027/.m2/repository spring-boot:run
```

（PowerShell / cmd 里把反斜杠续行去掉写成一行即可。）

### 前端怎么连过来

前端工程 `D:/web/cf2-front` 的 Vite 开发服务器会把 `/api` 开头的请求代理到 `http://127.0.0.1:8081`，
所以两边都启动后，打开前端地址（默认 <http://127.0.0.1:5173>）就能用。

---

## 四、统一返回格式

**所有接口 HTTP 状态码都是 200**，真正的结果看响应体里的 `code`：

```json
{ "code": 0,   "message": "成功", "data": { ... } }   // 成功
{ "code": 1,   "message": "抱歉！你的QB不足！", "data": null }  // 业务失败（前端弹提示即可）
{ "code": 401, "message": "你还没有登录!", "data": null }       // 未登录 / 被踢下线 → 前端跳登录页
{ "code": 500, "message": "服务器开小差了，请稍后再试", "data": null } // 未预料到的异常
```

分页接口的 `data` 统一是：

```json
{ "list": [...], "total": 37, "page": 1, "pageSize": 10, "totalPages": 4 }
```

后台记录查询在此基础上多了 `allTotal`（不加筛选条件的总条数）和 `percent`（筛选占比 %）。

**登录态**用 Cookie 里的 `JSESSIONID` 维持（前端 axios 要带 `withCredentials` 或同源代理）。
Cookie 有效期 7 天（`application.yml` 的 `server.servlet.session` 里配置），关掉浏览器再打开也不用重新登录；
但 Session 是存在后端内存里的，**重启后端服务后所有登录都会失效**，需要重新登录。
Session 里：
- `ok` → 普通用户（`LoginUser`，含 userid、username）
- `yes` → 后台站长（只有站长一个人，登录成功后固定存一个 `true` 作为标记）
- 每次请求用户接口时都会重新查 `cf2_user.loginroot`，管理员把用户设为“禁止登录”后该用户会立刻被踢下线。

**密码规则**：
- 普通用户：`md5(明文 + "ls1gyhzc45g4")`（与老库一致，不能改）
- 后台站长：不需要账号，登录时只输入密码；密码配置在 `application.yml` 的 `cf.admin-password`（默认 `123456`）

本地库里的测试账号：普通用户 `南部老6 / 123456`（本机数据，未包含在 `cf2.sql` 里）；后台站长登录密码 `123456`（在 `application.yml` 的 `cf.admin-password` 配置，登录页不需要账号）。

---

## 五、接口一览

### 1. 认证（不需要登录，除 me/logout/updatePassword/avatar）

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/auth/login` | 登录，body `{username, password}` |
| POST | `/api/auth/logout` | 注销 |
| GET | `/api/auth/me` | 当前登录用户信息 |
| POST | `/api/auth/register` | 注册，body `{username, password1, password2}` |
| GET | `/api/auth/checkusername?username=` | 检查用户名是否可用 |
| POST | `/api/auth/updatePassword` | 改密码，body `{password0, password1, password2}` |
| POST | `/api/auth/avatar` | 上传头像（multipart，字段名 `file`） |

### 2. 用户 / 首页 / 仓库

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/home/index` | 首页数据：用户信息（含 `lastdianzantime` 上次点赞时间）、仓库、公告、`serverTime` 服务器时间等 |
| POST | `/api/home/dianzan` | 点赞（每分钟 1 次，随机 10~100 QB，首赞 100QB） |
| GET | `/api/home/dianzan/records?page=` | 我的点赞记录 |
| GET | `/api/user/stats` | 个人统计（QB、CF点、累计获得、点赞数等） |
| GET | `/api/depot/me` | 我的游戏仓库：`{ cfdian, total, items: [{ item, count, image, grade }] }`（CF点、武器总件数、武器明细；`image` 是武器展示图：商城商品取商品图片，占卜/刮刮乐/轮回抽奖的奖品取固定外链图，都没有时为空字符串；`grade` 是武器品级：`普通` / `英雄` / `王者` / `传说`，优先级为商城商品表 `cf2_goods.grade`（后台可改）→ 占卜/刮刮乐/轮回活动固定规则 → 默认 `英雄`；`items` 先按品级从高到低排序（传说 > 王者 > 英雄 > 普通），同品级再按价值从高到低排序：价值 = 获得它的期望花费折算成 QB：商城按原价、占卜 1410QB、刮刮乐按积分兑换价折算（传说幽瞳按刮中概率）、轮回按抽中它平均已花的钥匙数 × 10QB，同一把武器多个来源取最便宜的，对不上来源的旧道具算 0 排最后，品级和价值都相同保持入库顺序；换算见 `UserService.estimateValue`） |
| GET | `/api/depot/user/{userid}` | 查看某人的仓库（格式同 `/api/depot/me`，同样带 `grade`） |
| GET | `/api/chat/info` | 聊天室说明（noticeid=7） |
| GET | `/api/chat/messages?maxId=0` | 拉取 id > maxId 的聊天消息（旧版「【CDKEY兑换】...」通知消息会被过滤掉不显示；发放消息带 `cdkey` / `redeemed_userid` / `redeemed_by` / `redeemed_head` / `redeemed_qb` / `redeemtime`） |
| GET | `/api/chat/cdkey-status` | 已兑换 CDKEY 状态列表（`[{cdkey, redeemed_userid, redeemed_by, redeemed_head, redeemed_qb, redeemtime}]`），聊天室轮询用来同步「已兑换」标记 |
| POST | `/api/chat/send` | 发聊天消息，body `{msg}` |

### 3. 商城

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/shop` | 商品列表 + 我的 QB / CF点（商品先按品级从高到低排序：传说 > 王者 > 英雄 > 普通，同品级再按价值从高到低，价值口径同游戏仓库、见 `UserService.estimateValue`，品级和价值都相同保持 goodsid 升序；每件商品带 `grade` 品级，空值/非法值统一兜底为 `英雄`） |
| POST | `/api/shop/buy` | 购买，body `{goodsid, payType: "qb" \| "cfdian"}` |
| GET | `/api/shop/records?page=` | 我的购买记录 |

### 4. 占卜翻牌 `/api/zhanbu`

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/zhanbu` | 页面数据（占卜球数量、QB/CF点、仓库、公告、7 把武器配置；每把武器 `grade` 固定为 `英雄`） |
| POST | `/api/zhanbu/buy` | 买占卜球，body `{qb: 10\|100}`（10QB=1 个，100QB=11 个） |
| POST | `/api/zhanbu/fanpai` | 翻牌，body `{weapon, card}`（card 为 1/2/3）；返回的 `weaponGrade` 固定为 `英雄`，三张牌里的武器也带 `grade: "英雄"` |
| GET | `/api/zhanbu/records?page=` | 我的翻牌记录 |
| GET | `/api/zhanbu/buyRecords?page=` | 我的购买占卜球记录 |
| GET | `/api/zhanbu/gonggao` | 中奖公告 |

### 5. 刮刮乐 `/api/guaguale`

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/guaguale` | 页面数据（积分、刮刮卡、武器规则、兑换配置；每把武器带 `grade`：`传说幽瞳`=`传说`，其余=`英雄`） |
| POST | `/api/guaguale/pay` | 充值，body `{qb: 10\|100}`（得 CF点 + 刮刮卡） |
| POST | `/api/guaguale/guaka` | 刮卡，body `{obj}`（武器 key，如 `sishen`）；返回的 `weaponGrade` 与 `record` 对应武器品级（`传说幽瞳`=`传说`，其余=`英雄`） |
| POST | `/api/guaguale/exchange` | 积分兑换，body `{key}` |
| GET | `/api/guaguale/records/chongzhi?page=` | 充值记录 |
| GET | `/api/guaguale/records/guaka?page=` | 刮卡记录 |
| GET | `/api/guaguale/records/duihuan?page=` | 兑换记录 |
| GET | `/api/guaguale/gonggao` | 中奖公告 |

### 6. 生财宝箱 `/api/baoxiang`

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/baoxiang` | 页面数据（钥匙数量、QB/CF点、公告） |
| POST | `/api/baoxiang/buy` | 买钥匙，body `{qb: 10\|100}`（10QB=1 把，100QB=11 把） |
| POST | `/api/baoxiang/open` | 开箱（消耗 1 把钥匙） |
| GET | `/api/baoxiang/records/goumai?page=` | 购买记录 |
| GET | `/api/baoxiang/records/kaixiang?page=` | 开箱记录 |
| GET | `/api/baoxiang/gonggao` | 中奖公告 |

### 7. 轮回抽奖 `/api/lunhui`（需要登录）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/lunhui` | 页面数据（棋盘 16 格 `cells`、钥匙 `yaoshi`、累计消费 `spend`、本轮已抽 `drawCount`、每抽消耗 `costLadder`、我的 QB/CF点、公告）；每格带 `grade`：`毛瑟-天秤座` / `M240B-苍雷`=`普通`，王者自选格及候选项=`王者`，传说自选格及候选项=`传说`，其余固定武器=`英雄`，CF点格为空串；抽奖返回的 `winner` 也带品级，自选候选项 `options` 带该组品级 |
| POST | `/api/lunhui/buy` | 买钥匙，body `{qb: 10\|100}`（10QB=1 把，100QB=11 把）；记录写入 `cf2_lunhui_goumai` |
| POST | `/api/lunhui/pick` | 自选格选武器，body `{slot: 1\|2, pickId}`（1=王者武器、2=传说武器；该格已抽中后不能更换） |
| POST | `/api/lunhui/draw` | 抽奖：两个自选格都选好才能抽；每抽消耗钥匙 2、2、4、6、12、18、26、42、68、88、112、158、198、266、326、400 把（参考 CF 通行证轮回档位）；后端按剩余奖池权重随机，抽中即出池；奖品是武器时直接存入 `cf2_depot`，是 CF点 时直接充入 `cf2_user.cfdian`，消耗记入 `cf2_lunhui_choujiang`（抽中王者武器或传说武器时 `is_gonggao=1` 写入中奖公告）；返回最新页面数据 + `winner`（含 `cfdian` 金额，武器为 0）、`cost`、`gonggao`、`finished` |
| POST | `/api/lunhui/reset` | 16 格全部抽完后开启新一轮（清空本轮已抽记录和两个自选格，钥匙、仓库和 CF点保留） |
| GET | `/api/lunhui/records/goumai?page=` | 我的购买钥匙记录 |
| GET | `/api/lunhui/records/choujiang?page=` | 我的中奖记录 |
| GET | `/api/lunhui/gonggao` | 轮回中奖公告（`is_gonggao=1` 的中奖记录，即抽中王者武器 / 传说武器，带中奖人头像） |

### 8. CDKEY 兑换 `/api/cdkey`（需要登录）

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/cdkey/redeem` | 凭 CDKEY 兑换 QB，body `{cdkey}`。CDKEY 大小写 / 横线 / 空格不敏感；一枚只能兑换一次，先到先得（会被抢时提示“手慢了！这枚CDKEY已经被兑换过了!”）。成功后返回 `{cdkey, qb, myQb, leijiQb, redeemtime}`，QB 立即到账；不再往聊天室发送兑换通知消息，兑换信息改为鼠标悬浮在发放消息的「已兑换」标记上时显示 |

### 9. 后台管理（需要管理员登录，路径都在 `/api/admin/**` 下）

> 后台管理的分页 / 列表一律按倒序排列（最新的在前）：用户按注册时间倒序，仓库 / 占卜 / 刮刮乐 / 宝箱 / 轮回按用户ID倒序，流水记录按时间倒序（同一秒按记录ID倒序），商品按 goodsid 倒序；公告设置除外，固定按 noticeid 升序（1 首页公告 → 8 轮回抽奖说明）。

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/admin/login` | 后台站长登录（只需密码），body `{password}` |
| POST | `/api/admin/logout` | 管理员注销 |
| GET | `/api/admin/me` | 当前登录站长（固定返回 `{name: "站长"}`） |
| GET | `/api/admin/dashboard` | 后台首页统计 |
| GET | `/api/admin/users` | 用户列表（筛选：username、userid、loginroot、dianzanroot、chatroot、registertime1、registertime2、page） |
| POST | `/api/admin/users/toggle` | 切权限开关，body `{userid, field: "loginroot"\|"dianzanroot"\|"chatroot"}` |
| GET | `/api/admin/depots` | 仓库列表（筛选：username、userid、item=武器名称关键词，每行返回武器总件数） |
| GET | `/api/admin/depots/{userid}` | 某用户完整仓库（格式同 `/api/depot/me`，同样先按品级从高到低、同品级再按价值从高到低排序） |
| GET | `/api/admin/zhanbu` | 占卜用户数据（筛选：username、userid、is_zhongjiang） |
| GET | `/api/admin/guaguale` | 刮刮乐用户数据（筛选：username、userid） |
| GET | `/api/admin/baoxiang` | 宝箱用户数据（筛选：username、userid、is_zhongjiang） |
| GET | `/api/admin/lunhui` | 轮回抽奖用户数据（筛选：username、userid、status=进行中\|已抽完） |
| GET | `/api/admin/goods` | 商品列表（可选 `?keyword=` 按商品名称模糊搜索） |
| POST | `/api/admin/goods/create` | 新增商品，body `{goodsname, qb, cfdian, zhekou, desc, logo, number, grade}`。`goodsname` 随便起名不受限制，买家购买后就是往仓库加一件同名的武器（`cf2_depot.item = goodsname`）；`logo` 存图片链接（`http(s)://` 或 `/` 开头），`cfdian` 为 100 的整数倍；`grade` 可选，取值 `普通` / `英雄` / `王者` / `传说`，不传默认 `英雄`，传其它值报错 `品级只能是普通、英雄、王者或传说` |
| POST | `/api/admin/goods/update` | 编辑商品，body 同新增再加 `goodsid`（同样支持并校验 `grade`；同名商品的游戏仓库武器品级以商品表 `grade` 为准） |
| POST | `/api/admin/goods/delete` | 删除商品，body `{goodsid}` |
| POST | `/api/admin/goods/zhekou` | 改折扣，body `{goodsid, zhekou: 8\|9\|10}` |
| POST | `/api/admin/goods/jinhuo` | 进货，body `{goodsid, x}` |
| GET | `/api/admin/goods/name?goodsid=` | 查询商品名 |
| GET | `/api/admin/records/goodsBuy` | 商品购买记录（buy、buytime1/2、zhekou、id、username、userid、page） |
| GET | `/api/admin/records/zhanbuGoumai` | 买占卜球记录（goumai、goumaitime1/2、id、username、userid、page） |
| GET | `/api/admin/records/zhanbuFanpai` | 翻牌记录（fanpai、fanpaitime1/2、fanpaiobj、fanpaimubiao、is_gonggao、id、username、userid、page） |
| GET | `/api/admin/records/guagualeChongzhi` | 刮刮乐充值记录（chongzhi1、chongzhi2、chongzhitime1/2、id、username、userid、page） |
| GET | `/api/admin/records/guagualeGuaka` | 刮卡记录（guaka、guakatime1/2、guakaobj、is_gonggao、id、username、userid、page） |
| GET | `/api/admin/records/guagualeDuihuan` | 兑换记录（duihuan、duihuantime1/2、id、username、userid、page） |
| GET | `/api/admin/records/baoxiangGoumai` | 买钥匙记录（goumai、goumaitime1/2、id、username、userid、page） |
| GET | `/api/admin/records/baoxiangKaixiang` | 开箱记录（kaixiang、kaixiangtime1/2、is_gonggao、id、username、userid、page） |
| GET | `/api/admin/records/lunhuiGoumai` | 轮回抽奖购买记录（goumai、goumaitime1/2、id、username、userid、page） |
| GET | `/api/admin/records/lunhuiChoujiang` | 轮回抽奖中奖记录（prize、choujiangtime1/2、is_gonggao、id、username、userid、page） |
| GET | `/api/admin/records/dianzan` | 点赞记录（dianzan、dianzantime1/2、id、username、userid、page） |
| POST | `/api/admin/cdkey/generate` | 生成 CDKEY，body `{qb}`（100~1000，100 的整数倍）。生成后自动以站长身份发到聊天室；返回 `{id, cdkey, qb, generatetime}` |
| GET | `/api/admin/records/cdkeyGenerate` | CDKEY 生成记录（cdkey、qb、status=未兑换/已兑换、username、userid、generatetime1/2、id、page） |
| GET | `/api/admin/records/cdkeyRedeem` | CDKEY 兑换记录（只看已兑换的：cdkey、qb、username、userid、redeemtime1/2、id、page） |
| GET | `/api/admin/chat/messages?maxId=0` | 后台拉聊天消息（与前台同一套查询） |
| GET | `/api/admin/chat/cdkey-status` | 后台已兑换 CDKEY 状态列表（同 `/api/chat/cdkey-status`） |
| POST | `/api/admin/chat/send` | 站长发言（不经过敏感词过滤），body `{msg}` |
| GET | `/api/admin/notices` | 公告列表 |
| POST | `/api/admin/notices/update` | 修改公告，body `{noticeid, content}` |

上传的头像文件保存在 `cf.upload-dir`（默认 `./upload/head/`），通过 `/api/files/head/xxx.png` 访问。

---

## 六、常见问题

- **启动报数据库连接失败**：确认 MySQL80 服务在运行、`cf2` 库存在、root 密码与 `application.yml` 一致。
- **端口 8081 被占用**：改 `application.yml` 里的 `server.port`，同时把前端 `vite.config.js` 的代理目标一起改掉。
- **接口返回 401**：说明还没登录或 session 过期；重新登录（比如调 `/api/auth/login`）后再调用。
- **中文乱码**：数据库连接串里已经带了 `characterEncoding=utf8`；用命令行往接口发 JSON 时注意终端编码，建议用前端页面或 Postman 测试。
