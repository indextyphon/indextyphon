# 智能售货机管理系统 — 运行说明

## 1. 这套系统由什么组成

四个模块，**三个后端 + 一个前端**，全部连同一个 MySQL 库 `dkd` 和同一个 Redis。

| 模块          | 目录           | 端口       | 面向谁       | 作用                          |
| ----------- | ------------ | -------- | --------- | --------------------------- |
| 运营管理后台（后端）  | `dkd-parent` | **8080** | 管理员、运营    | 设备、商品、货道、订单、工单、策略、智能定价、智能补货 |
| 顾客购物端（后端）   | `dkd-applet` | **9008** | 顾客（扫码）    | 商品列表、下单、扣库存、出货              |
| 运营运维接单端（后端） | `dkd-app`    | **9007** | 运营人员、运维人员 | 移动端接单、补货任务、维修任务             |
| 运营管理后台（前端）  | `dkd-vue`    | **80**   | 管理员、运营    | Vue3 页面，`/dev-api` 代理到 8080 |

数据流：

```
顾客扫码 → dkd-applet(9008) → MySQL 扣库存 + 写订单
                                   ↓ 出货失败订单
运维接单 → dkd-app(9007)   → 看任务 / 上报
                                   ↓
管理员   → dkd-vue(80) → dkd-parent(8080) → 扫描故障、生成工单、智能定价
```

---

## 2. 打包要带什么

```
dkd-parent\      # 运营后台后端（Maven 聚合工程，7 个子模块）
dkd-applet\      # 顾客购物端后端
dkd-app\         # 运维接单端后端
dkd-vue\         # 前端
dkd.sql          # 数据库（结构 + 数据，缺了三个后端全都起不来）
README.md        # 本文档
```

### 不要带

| 目录 / 文件                                  | 原因                             |
| ---------------------------------------- | ------------------------------ |
| 各级 `target\`                             | 编译产物，几十 MB 且对方用不上              |
| 各级 `.idea\`、`*.iml`                      | IDE 配置，含你本机路径                  |
| `dkd-vue\node_modules\`、`dkd-vue\dist\`  | `npm install` 会重新生成            |
| `dkd-parent\bin\`（可选）                    | 若依自带的 Linux 启停脚本，Windows 用不到   |
| **`application-local.yml`**（三个后端下都可能有一个） | 里面是你本机的真实密码，见《迁移备忘》。**绝不能带出去** |

压完应该在 **20 MB 以内**。超过 100 MB 说明 `target` 或 `node_modules` 没删干净。

---

## 3. 环境准备

| 软件      | 版本              | 检查命令                                    | 备注                       |
| ------- | --------------- | --------------------------------------- | ------------------------ |
| JDK     | **8**           | `java -version`                         | 必须 8，17+ 会因 `javax.*` 报错 |
| Maven   | 3.6+            | `mvn -v`                                | 首次编译要联网下依赖               |
| MySQL   | **8.0**（5.7 也行） | `mysql -uroot -p -e "select version()"` | 库名固定 `dkd`               |
| Redis   | 5+              | `redis-cli -a 你的密码 ping`                | 返回 `PONG` 即可             |
| Node.js | **16 或 18**     | `node -v`                               | 20+ 时 Vite 5 可能报错        |

Maven 建议配阿里云镜像（`C:\Users\你\.m2\settings.xml`），否则首次编译会卡很久：

```xml
<mirror>
  <id>aliyun</id>
  <mirrorOf>central</mirrorOf>
  <url>https://maven.aliyun.com/repository/public</url>
</mirror>
```

---

## 4. 数据库准备

### 4.1 建库并导入

```sql
CREATE DATABASE dkd DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
```

```powershell
mysql -uroot -p dkd < D:\dkd\dkd.sql
```

或用 Navicat：右键 `dkd` 库 → 运行 SQL 文件 → 选 `dkd.sql`。

### 4.2 确认导入完整

```sql
USE dkd;
SELECT COUNT(*) FROM tb_order;              -- 应为 1000+ 条演示订单
SELECT COUNT(*) FROM sys_user;              -- 应 >= 1（后台登录账号）
SELECT COUNT(*) FROM tb_vending_machine;    -- 售货机
SELECT COUNT(*) FROM tb_channel;            -- 货道
SHOW TABLES LIKE 'tb_vm_sku_price';         -- 智能定价价签表，必须有
SHOW TABLES LIKE 'tb_task_type';            -- 工单类型，必须有
```

若 `tb_vm_sku_price` 不存在（说明导出的是改造前的库），执行：

```
dkd-parent\sql\智能定价-建表与初始化.sql
```

**这个脚本不能只建表，第 2 段初始化必须一起跑** —— 它把现有的整机折扣抄成一条条价签。不跑的话所有商品按原价卖，原来配的 8 折全部失效。

---

## 5. 配置：改 4 处密码

配置里留的是**通用默认值**（MySQL/Redis 密码都是 `root`、密钥为空），不含任何私人凭据。你要做的只有一件事：改成你自己机器的密码。

### 5.1 必须改的 4 个文件

配置文件里写的是这种形式：

```yaml
password: ${MYSQL_PASSWORD:root}
#                    ↑ 冒号后面是默认值
```

**改那个 `root`，或者设环境变量覆盖它，两种都行。**

| 文件                                                              | 配置项                                                 | 现在     | 改成          |
| --------------------------------------------------------------- | --------------------------------------------------- | ------ | ----------- |
| `dkd-parent\dkd-admin\src\main\resources\application-druid.yml` | `master.password`                                   | `root` | 你的 MySQL 密码 |
| `dkd-parent\dkd-admin\src\main\resources\application.yml`       | `spring.redis.password`                             | `root` | 你的 Redis 密码 |
| `dkd-applet\src\main\resources\application-dev.yml`             | `dkd.datasource.password`<br />`dkd.redis.password` | `root` | 同上两个        |
| `dkd-app\src\main\resources\application-dev.yml`                | `dkd.datasource.password`<br />`dkd.redis.password` | `root` | 同上两个        |

**如果你的 MySQL 和 Redis 密码本来就是 `root`，这 4 个文件一行都不用改**，直接跳到第 6 节。

> 改了之后要保证「三处一致」：MySQL 里真实的 root 密码、Redis 的 `requirepass`、这 4 个文件里写的值，三边必须相同，否则报 `Access denied` 或 `NOAUTH`。

### 5.2 不想改文件？用环境变量覆盖

适用于“同一份代码要在几台机器上跑”的情况。变量优先于文件里的默认值：

```powershell
# PowerShell，当前窗口有效
$env:MYSQL_PASSWORD = "你的MySQL密码"
$env:REDIS_PASSWORD = "你的Redis密码"
java -jar dkd-admin.jar
```

IDEA 里则在 `Run` → `Edit Configurations` → `Environment variables` 填：

```
MYSQL_PASSWORD=xxx;REDIS_PASSWORD=xxx
```

### 5.3 两个可选密钥（不填也能跑）

| 变量                                  | 用途             | 不填的影响                            |
| ----------------------------------- | -------------- | -------------------------------- |
| `OSS_ACCESS_KEY` / `OSS_SECRET_KEY` | 阿里云对象存储，商品图片上传 | 后台无法上传新图片；**已有图片是外链，照常显示**       |
| `QWEN_API_KEY`                      | 通义千问，AI 解释文字   | 补货/定价建议的**数字照常生成**，只是理由文案变成纯规则模板 |

演示、答辩完全不受影响。要用就填在 `dkd-admin\src\main\resources\application.yml` 对应位置，或设同名环境变量。

### 5.4 ⚠️ 一处已知缺陷：applet 的 Redis 密码没生效

`dkd-applet\src\main\resources\application.yml` 第 397 行：

```yaml
  redis:
    host: ${dkd.redis.host}
    port: ${dkd.redis.port}
    # password: ${dkd.redis.password}      # ← 注释状态，密码根本没传给 Redis
```

**必须把注释去掉**：

```yaml
  redis:
    host: ${dkd.redis.host}
    port: ${dkd.redis.port}
    password: ${dkd.redis.password}
```

不改的后果：`dkd-parent` 和 `dkd-app` 都带密码连 Redis，只有 `dkd-applet` 不带。Redis 只能满足其中一边 —— 要么后台登不上，要么购物页报 `NOAUTH Authentication required`。

> 为什么你现在能跑？因为 applet 目前没有任何 `@Cacheable`，Lettuce 是懒连接，Redis 连接从未真正建立。一旦哪天加了缓存就会炸。

### 5.5 三处密码必须一致

| 位置                     | 是什么                       |
| ---------------------- | ------------------------- |
| MySQL 里 `root` 用户的真实密码 | 装 MySQL 时设的               |
| Redis 的 `requirepass`  | `redis.windows.conf` 里那一行 |
| 第 5.1 节那 4 个文件         | 必须等于上面两个值                 |

Redis 设密码：

```powershell
redis-cli config set requirepass root      # 临时生效，重启失效
redis-cli -a root ping                     # 返回 PONG 即成功
```

或在 `redis.windows.conf` 里写 `requirepass root` 后重启服务。

---

## 6. 启动（严格按顺序）

### 第 1 步：起 MySQL + Redis

必须先起来，三个后端启动时就会连。

### 第 2 步：运营后台（8080）

```powershell
cd D:\dkd\dkd-parent
mvn clean install -DskipTests
java -jar dkd-admin\target\dkd-admin.jar
```

> **为什么是 `install` 不是 `package`**：`dkd-parent` 是聚合工程，`dkd-admin` 依赖 `dkd-common`、`dkd-framework`、`dkd-manage` 等 6 个兄弟模块。只有 `install` 才会把它们装进本地仓库，否则单独打 `dkd-admin` 会报 `Could not resolve dependencies for project com.dkd:dkd-admin`。

成功标志：

```
(♥◠‿◠)ﾉﾞ  帝可得管理系统启动成功   ლ(´ڡ`ლ)ﾞ
```

### 第 3 步：顾客购物端（9008）

```powershell
cd D:\dkd\dkd-applet
mvn clean package -DskipTests
java -jar target\dkd-applet.jar
```

**关键验证**：浏览器打开 <http://localhost:9008/vm/skuList/A1000001>

返回一个 JSON 数组（商品列表）就说明 **MySQL、Redis、配置全部正确**。这一步能过，后面基本不会有环境问题。

### 第 4 步：运维接单端（9007）

```powershell
cd D:\dkd\dkd-app
mvn clean package -DskipTests
java -jar target\dkd-app.jar
```

看到 `Started Application in x.x seconds` 即成功。

### 第 5 步：前端（80）

```powershell
cd D:\dkd\dkd-vue
npm install
npm run dev
```

> `npm install` 可能要几分钟，慢的话先 `npm config set registry https://registry.npmmirror.com`。

打开 <http://localhost> ，用 `admin` / `admin123` 登录（若依默认，若你改过就用你自己的）。

80 端口被占用（IIS、Skype 常见）时，改 `dkd-vue\vite.config.js` 里的 `server.port`。

---

## 7. 访问地址一览

| 地址                                          | 说明                           |
| ------------------------------------------- | ---------------------------- |
| <http://localhost>                          | 运营管理后台                       |
| <http://localhost:9008/shop.html>           | **顾客购物页**（演示下单、故障注入）         |
| <http://localhost:9008/vm/skuList/A1000001> | 商品列表接口（环境自检）                 |
| <http://localhost:8080/druid>               | Druid 监控台，`ruoyi` / `123456` |

后台主要菜单位置：

| 功能          | 路径                     |
| ----------- | ---------------------- |
| 设备 / 货道     | 设备管理 → 设备列表            |
| 商品          | 商品管理 → 商品列表            |
| 订单          | 订单管理 → 订单列表            |
| 运维工单 + 故障扫描 | 运维管理 → 运维工单（工具栏「扫描故障」） |
| 策略 + 智能定价   | 设备管理 → 策略管理（工具栏「智能定价」） |
| 智能补货        | 运营管理 → 补货建议            |

---

## 8. 常见报错对照表

| 报错                                                                     | 原因                                  | 解决                                           |
| ---------------------------------------------------------------------- | ----------------------------------- | -------------------------------------------- |
| `Access denied for user 'root'@'localhost'`                            | 数据库密码不对                             | 检查第 5.1 节那 4 个文件里写的密码                        |
| `Could not resolve placeholder 'MYSQL_PASSWORD'`                       | 有人把 `${MYSQL_PASSWORD:root}` 的默认值删了 | 补回 `:root`，或设环境变量                            |
| `Communications link failure`                                          | MySQL 没启动                           | `netstat -ano \| findstr :3306`              |
| `Unknown database 'dkd'`                                               | 库没建或名字错                             | 第 4.1 节                                      |
| `Table 'dkd.tb_xxx' doesn't exist`                                     | SQL 导入不全                            | 重新导入 `dkd.sql`                               |
| `NOAUTH Authentication required`                                       | Redis 有密码但代码没传                      | 第 5.4 节取消注释                                  |
| `ERR Client sent AUTH, but no password is set`                         | Redis 没密码但代码传了                      | 删掉配置里的 `password` 行，或给 Redis 设密码             |
| `Unable to connect to Redis`                                           | Redis 没启动                           | `redis-cli -a 密码 ping`                       |
| `Could not resolve dependencies for com.dkd:dkd-admin`                 | 没先 install 父工程                      | `cd dkd-parent` → `mvn clean install`        |
| `Port 8080 was already in use`                                         | 端口占用                                | `netstat -ano \| findstr :8080` 找 PID 后 kill |
| `无效的源发行版: 1.8`                                                         | JDK 不是 8                            | 装 JDK8，设 `JAVA_HOME`，IDEA 换 SDK              |
| 后台登录一直跳回登录页                                                            | Redis 不通，token 存不进去                 | 检查 Redis 密码                                  |
| `npm ERR! Unsupported engine` / Vite 报 `crypto.hash is not a function` | Node 版本太低                           | 换 Node 18                                    |
| 前端空白、接口 404                                                            | 后端没起 或 代理没生效                        | 确认 8080 活着，看 `vite.config.js` 的 `proxy`      |
| 商品图片裂开 / 上传失败                                                          | 没设 OSS 密钥                           | 不影响流程，忽略                                     |

---

## 9. 想省事：直接发打好的 jar

对方没装 Maven、或者网络下不动依赖时，在你机器上先打好包：

```powershell
cd D:\dkd\dkd-parent ; mvn clean install -DskipTests
cd D:\dkd\dkd-applet ; mvn clean package -DskipTests
cd D:\dkd\dkd-app  ; mvn clean package -DskipTests
```

产物：

| jar              | 路径                             | 大小      |
| ---------------- | ------------------------------ | ------- |
| `dkd-admin.jar`  | `dkd-parent\dkd-admin\target\` | 约 60 MB |
| `dkd-applet.jar` | `dkd-applet\target\`           | 约 40 MB |
| `dkd-app.jar`    | `dkd-app\target\`              | 约 40 MB |

对方就只需要：装 JDK8 + MySQL + Redis → 导 SQL → 改 4 处密码 → `java -jar`。

**注意**：jar 里的配置是打包时的那一份。对方要改数据库地址，把 `application-druid.yml`、`application-dev.yml` 放在 **jar 同级目录**下即可覆盖（Spring Boot 优先读外部配置）。

---

## 10. 演示动线（答辩用）

1. 打开 `http://localhost:9008/shop.html` → 输入设备编号 `A1000001` → 看到商品和实时价格。
2. 下单 → 后台「订单列表」出现新订单，货道库存 -1。
3. 打开购物页的「故障注入」开关 → 连点 2 次 → 生成 2 条出货失败订单（库存净变化 0）。
4. 后台「运维工单」→ 点「扫描故障」→ 弹出异常设备清单（含 24h 失败次数、最近失败时间）→ 点「生成工单」→ 设备编号与工单类型自动填好，手选运维人员后提交。
5. 后台「策略管理」→「智能定价」→ 输入 `A1000001` → 分析 → 表格列出每个货道的动销率、当前价、建议价、判断理由 → 折扣可手改，改完点「采纳」。
6. 刷新 `shop.html` → 该商品价格变了，同机其他商品没变。
7. 再点策略行的「应用到设备」→ 单品调价被冲回模板价，演示"模板 vs 实例"的关系。

---

## 11. 技术栈

| 层    | 技术                                                   |
| ---- | ---------------------------------------------------- |
| 后端框架 | Spring Boot 2.5.15 / Spring Framework 5.3.33 / JDK 8 |
| 权限   | Spring Security + JWT（token 存 Redis）                 |
| ORM  | MyBatis（parent）+ MyBatis-Plus（applet / app，纯注解）      |
| 数据库  | MySQL 8.0，库名 `dkd`                                   |
| 缓存   | Redis（登录态、字典）                                        |
| 前端   | Vue 3.4 + Vite 5 + Element Plus 2.4 + Pinia          |
| 定时任务 | Quartz（若依内置）                                         |
| 文件存储 | x-file-storage + 阿里云 OSS（可选）                         |
| AI   | 通义千问 DashScope（可选，规则引擎为主，模型只负责措辞）                    |
