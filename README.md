# 麦穗咖啡 · 门店收银与库存管理

一个基于 **Java Swing + SQLite** 的桌面单机应用：咖啡店店员用它点单收款、管理商品与库存、查询历史订单、查看经营统计并导出销售明细。全部数据保存在本机，不依赖网络、不需要安装数据库服务。

![收银台](docs/screenshot-cashier.png)

---

## 1. 选题定位与适用场景

### 1.1 定位

本项目定位为**小型单店、单终端、离线的收银与库存工具**，服务对象是只有一个收银台的小店：

- 校园咖啡角、独立咖啡馆、奶茶店、烘焙工作室；
- 每天几十到一两百笔订单，由一名店员在同一台电脑上完成点单、收款、补货与日结；
- 不需要会员体系、外卖平台、多门店、云端同步等重型能力。

它解决的核心问题是：**收银动作与库存数量天然关联**。如果只用手写台账或 Excel，卖出一杯拿铁后库存不会自动减少，退款后也不会自动加回，日终统计还要人工汇总。本项目把「点单 → 收款 → 扣库存 → 写入订单 → 统计/导出」做成一条闭环。

### 1.2 典型使用场景

| 场景 | 操作 |
| --- | --- |
| 顾客点单 | 收银台按分类点选商品，购物车自动累计，会员可切换 9 折 |
| 现金收款 | 结账弹窗输入实收金额，自动计算找零，确认后扣库存 |
| 商品维护 | 新增商品、改价、上下架、补货，库存低于 5 件时列表标红 |
| 顾客退款 | 在订单记录中找到原单，整单退款，相关商品库存自动回滚 |
| 日终复盘 | 经营统计查看近 7 天营业额柱状图、热销 Top 5，导出 CSV 交给店长 |

### 1.3 与参考项目的关系

《霓虹猎杀》是 8 个模块、4000–7000 行的实时网页游戏，涉及渲染循环、碰撞、状态机、AI 与音效合成，属于"高交互、强实时"的项目。本项目刻意选择了相反的形态：

- **业务型而非实时型**：没有逐帧循环和物理计算，核心是数据一致性（事务）与增删改查；
- **模块数减半**：4 个功能页面 + 4 层代码结构，类数量与调用链都明显更短；
- **规模更小**：Java 源码约 3900 行（有效代码约 3400 行），没有渲染器、粒子、AI、音效合成等重型逻辑，代码集中在业务与界面；
- **演示更直接**：点几下鼠标就能看到库存变化、订单入账、图表更新和 CSV 导出，不需要操作说明。

---

## 2. 技术选型

| 层次 | 选型 | 说明 |
| --- | --- | --- |
| 语言 | Java 17 | 使用 `record`、文本块、`switch` 表达式，语法简洁 |
| 构建 | Maven 3.8+ | 一条 `mvn package` 产出可执行 jar，无额外安装步骤 |
| 界面 | Swing + FlatLaf 3.4 | FlatLaf 提供现代化扁平外观，其余界面全部手写 |
| 数据库 | SQLite（xerial sqlite-jdbc） | 单文件嵌入式数据库，随程序启动，无需安装 MySQL 等服务 |
| 图表 | Java2D 自绘 | 柱状图、坐标轴、悬停提示全部自己绘制，不引入图表库 |
| 导出 | 原生文件 IO | 输出带 UTF-8 BOM 的 CSV，Excel 直接打开不乱码 |

运行时只依赖 `sqlite-jdbc`、`flatlaf`、`slf4j-simple` 三个 Maven 依赖，首次构建时由 Maven 自动下载，之后完全离线运行。

---

## 3. 模块划分

### 3.1 分层结构

```
界面层 ui  ──►  业务层 service  ──►  数据访问层 dao  ──►  SQLite
                    │
                    └── 模型 model（record）在各层之间传递
```

| 包 | 职责 | 主要类 |
| --- | --- | --- |
| `com.maisui.cafe` | 程序入口、外观与数据库初始化 | `Main` |
| `db` | 数据文件定位、建表、首次运行演示数据、统一数据异常 | `Database`、`Seeder`、`DataException` |
| `model` | 不可变数据模型（record） | `Product`、`Order`、`OrderItem`、`CartItem`、`DailySales` 等 |
| `dao` | 只负责 SQL，不做业务判断 | `ProductDao`、`CategoryDao`、`OrderDao`、`StatsDao` |
| `service` | 事务与业务规则 | `CheckoutService`、`ProductService`、`ExportService`、`BizException` |
| `ui` | 主窗口、主题、通用表格模型 | `MainFrame`、`Ui`、`ListTableModel`、`Refreshable` |
| `ui.cashier` | 收银台与收款弹窗 | `CashierPanel`、`CheckoutDialog`、`ProductCard` |
| `ui.product` | 商品管理 | `ProductPanel`、`ProductDialog` |
| `ui.order` | 订单记录与明细/退款 | `OrderPanel` |
| `ui.stats` | 经营统计、柱状图、导出 | `StatsPanel`、`BarChartPanel` |

### 3.2 四个功能页面

| 页面 | 说明 |
| --- | --- |
| 收银台 | 左侧分类筛选 + 商品卡片，右侧当前订单、会员折扣、合计与结账入口 |
| 商品管理 | 商品列表、搜索、分类筛选，以及新增、编辑、补货、上下架、删除 |
| 订单记录 | 按「今天 / 近 7 天 / 近 30 天 / 全部」和订单号查询，查看明细并整单退款 |
| 经营统计 | 营业额、订单数、客单价、库存预警四个指标，每日营业额柱状图、热销 Top 5、导出 CSV |

---

## 4. 数据库表结构

数据文件默认位于运行目录的 `data/cafe.db`，首次启动自动创建。金额统一以**分**为单位存为整数，避免浮点误差。

### 4.1 表一览

| 表 | 作用 |
| --- | --- |
| `category` | 商品分类 |
| `product` | 商品资料与当前库存 |
| `orders` | 订单主表（金额、支付方式、状态） |
| `order_item` | 订单明细（商品名与单价快照） |
| `stock_log` | 库存流水（初始、销售、退款、补货） |

### 4.2 字段说明

**category 商品分类**

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | INTEGER | PK, AUTOINCREMENT | 分类 ID |
| name | TEXT | NOT NULL, UNIQUE | 分类名，如「咖啡」 |
| sort_no | INTEGER | NOT NULL, 默认 0 | 展示顺序 |

**product 商品**

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | INTEGER | PK, AUTOINCREMENT | 商品 ID |
| category_id | INTEGER | NOT NULL, FK → category(id) | 所属分类 |
| name | TEXT | NOT NULL | 商品名（≤ 20 字） |
| price_cents | INTEGER | NOT NULL, CHECK ≥ 0 | 单价（分） |
| stock | INTEGER | NOT NULL, CHECK ≥ 0 | 当前库存 |
| active | INTEGER | NOT NULL, 默认 1 | 1 在售 / 0 已下架 |
| created_at | TEXT | NOT NULL | 创建时间 `yyyy-MM-dd HH:mm:ss` |

**orders 订单**

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | INTEGER | PK, AUTOINCREMENT | 订单 ID |
| order_no | TEXT | NOT NULL, UNIQUE | 订单号，`M + 时间 + 3 位随机数` |
| created_at | TEXT | NOT NULL | 下单时间 |
| total_cents | INTEGER | NOT NULL | 原价合计（分） |
| discount_cents | INTEGER | NOT NULL, 默认 0 | 会员优惠（分） |
| paid_cents | INTEGER | NOT NULL | 实收（分） |
| pay_method | TEXT | NOT NULL | 微信 / 支付宝 / 现金 / 银行卡 |
| status | TEXT | NOT NULL, 默认 `PAID` | `PAID` 已完成 / `REFUNDED` 已退款 |
| refunded_at | TEXT | 可空 | 退款时间 |

**order_item 订单明细**

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | INTEGER | PK, AUTOINCREMENT | 明细 ID |
| order_id | INTEGER | NOT NULL, FK → orders(id) ON DELETE CASCADE | 所属订单 |
| product_id | INTEGER | NOT NULL, FK → product(id) | 商品 ID |
| product_name | TEXT | NOT NULL | 下单时的商品名快照 |
| unit_price_cents | INTEGER | NOT NULL | 下单时单价快照 |
| qty | INTEGER | NOT NULL, CHECK > 0 | 数量 |
| subtotal_cents | INTEGER | NOT NULL | 小计 |

**stock_log 库存流水**

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | INTEGER | PK, AUTOINCREMENT | 流水 ID |
| product_id | INTEGER | NOT NULL, FK → product(id) | 商品 |
| change_qty | INTEGER | NOT NULL | 变化量，销售为负、退款/补货为正 |
| type | TEXT | NOT NULL | `INIT` / `SALE` / `REFUND` / `RESTOCK` |
| note | TEXT | 可空 | 备注，如关联订单号 |
| created_at | TEXT | NOT NULL | 发生时间 |

### 4.3 关系与索引

```
category 1 ─── n product 1 ─── n order_item n ─── 1 orders
                    │
                    └── n stock_log
```

- `orders` 与 `order_item` 为一对多，删除订单时明细级联删除；
- 明细保存商品名与单价快照，商品改名或调价不影响历史订单；
- 索引：`product(category_id)`、`orders(created_at)`、`order_item(order_id)`、`stock_log(product_id)`。

---

## 5. 功能清单

### 5.1 收银台

- 分类胶囊筛选（全部 / 咖啡 / 茶饮 / 甜点 / 轻食），支持按名称实时搜索；
- 商品卡片显示名称、分类、价格、库存，点击加入当前订单，重复点击自动加 1；
- 订单行支持「－ / ＋ / 移除 / 清空」，数量不能超过当前库存；
- 会员 9 折开关，实时显示优惠金额与应收合计；
- 收款弹窗支持微信 / 支付宝 / 现金 / 银行卡；现金可输入实收并自动计算找零，提供「刚好 / 50 / 100」快捷金额；
- 确认收款后在一个事务内完成：校验上架与库存 → 扣减库存 → 写订单 → 写明细 → 写库存流水；任一环节失败整体回滚。

### 5.2 商品管理

- 列表展示 ID、名称、分类、单价、库存、状态，库存 ≤ 5 显示为红色；
- 按分类筛选、按名称搜索，底部实时统计商品数与库存预警数；
- 新增 / 编辑商品（名称、分类、单价、初始库存），保存前校验非空与价格；
- 补货：录入到货数量，库存增加并写入 `RESTOCK` 流水；
- 上架 / 下架切换，下架商品不会出现在收银台；
- 删除保护：已有销售记录的商品禁止删除，只能下架，历史订单不受影响。

### 5.3 订单记录

- 按今天 / 近 7 天 / 近 30 天 / 全部筛选，支持订单号模糊搜索；
- 列表显示订单号、时间、件数、应收、实收、支付方式、状态，已退款订单用红色标注；
- 选中订单后下方联动展示商品明细与金额摘要；
- 整单退款：二次确认后恢复库存、写入 `REFUND` 流水、订单标记为 `REFUNDED`，重复退款会被拦截；
- 顶部汇总当前筛选结果的有效订单数与营业额。

### 5.4 经营统计

- 四个指标卡：营业额、订单数、客单价、库存预警数；
- 近 7 天 / 近 30 天 / 本月的每日营业额柱状图，坐标轴自动取整，鼠标悬停显示当日营业额与订单数；
- 热销商品 Top 5（按销量排序，含销售额）；
- 导出当前时间范围的销售明细 CSV：一行一件商品，包含订单号、时间、商品、单价、数量、小计、订单应收、优惠、实收、支付方式、状态，并在末尾附统计汇总；
- 统计与导出均只计入未退款订单。

### 5.5 数据与初始化

- 首次启动自动建表，并写入 6 个分类、21 个商品（含季节限定与停售商品）、最近 30 天的示例订单（含 2 笔已退款订单），打开统计页即可看到趋势图表；
- 示例订单按真实流程扣减库存并写入流水，退款单写入退款流水并回滚库存，保证库存与流水一致；
- 删除 `data/cafe.db` 后重新启动即可回到初始演示数据；
- SQLite 开启外键约束与 WAL 日志模式。

---

## 6. 关键业务规则

1. **金额精度**：所有金额以「分」存储和计算，界面输入/展示时转换为元，使用 `BigDecimal` 解析，避免 `double` 误差。
2. **会员折扣**：`应收 = (原价 × 9 + 5) / 10`，即四舍五入的 9 折；优惠金额同步写入订单。
3. **结账事务**：以数据库中的实时价格和库存为准重新校验，不信任界面快照；库存扣减使用 `stock >= ?` 条件更新，防止超卖。
4. **退款规则**：只允许对 `PAID` 订单整单退款；退款恢复每个商品的库存并记录流水；已退款订单再次退款会提示拦截。
5. **删除保护**：商品被订单明细引用时禁止删除，避免历史订单找不到商品；可改为下架。
6. **统计口径**：营业额、订单数、热销排行均排除 `REFUNDED` 订单，退款后统计自动回落。
7. **CSV 编码**：文件以 UTF-8 BOM 开头，Windows 下用 Excel 双击打开中文不乱码。

---

## 7. 环境要求

| 项目 | 要求 |
| --- | --- |
| 操作系统 | Windows 10 / 11（64 位）；macOS、Linux 同样可运行 |
| JDK | JDK 17 及以上（本机实测 JDK 25，`JAVA_HOME=D:\26Java\JavaJDK`），`java -version` 可用 |
| Maven | Maven 3.8 及以上（本机实测 Maven 3.9.16，`D:\26Java\apache-maven-3.9.16`），`mvn -v` 可用 |
| 网络 | 仅首次构建下载依赖时需要；运行阶段完全离线 |
| 磁盘 | 依赖与 jar 约 30 MB，数据库随订单增长（千笔订单约几 MB） |
| 屏幕 | 建议 1280×800 及以上，窗口最小 1120×720 |

> 不需要安装 MySQL、SQL Server 等数据库，也不需要 Node、Python 等运行时。

---

## 8. 运行方式

### 8.1 命令行（推荐）

```bash
cd /d D:\CoffeePilot
mvn clean package
java -jar target/cafe-pos.jar
```

首次执行 `mvn` 会下载依赖并编译，成功后 `target/cafe-pos.jar` 为包含全部依赖的可执行 jar。

### 8.2 双击启动（Windows）

双击项目根目录的 `run.bat`：

- 若 `target/cafe-pos.jar` 不存在，脚本会自动执行 `mvn -q -DskipTests package`；
- 然后启动程序；
- 脚本已切换 UTF-8 代码页，避免中文乱码。

### 8.3 IDE 运行

用 IntelliJ IDEA / Eclipse 以 Maven 项目导入，运行 `com.maisui.cafe.Main` 即可。

### 8.4 数据文件位置

- 默认：运行目录下的 `data/cafe.db`（首次启动自动创建 `data` 目录）；
- 自定义：`java -Dcafe.db=D:\cafe-data\cafe.db -jar target/cafe-pos.jar`；
- 重置数据：关闭程序后删除 `data` 目录，再次启动会重新生成演示数据。

---

## 9. 五分钟演示路径

1. **收银**：收银台点 2 杯美式 + 1 块提拉米苏 → 打开「会员 9 折」→ 点「去结账」→ 选「现金」→ 实收输入 100 → 看到找零 → 确认收款。
2. **库存**：回到收银台，对应商品库存已减少；到商品管理点「补货」把库存加回去。
3. **订单与退款**：进入订单记录，第一行就是刚下的订单；查看明细后点「整单退款」，确认后商品库存恢复，订单状态变为「已退款」。
4. **统计**：进入经营统计，切换「近 7 天 / 近 30 天 / 本月」，观察柱状图与 Top 5；鼠标悬停柱子可看当日数据。
5. **导出**：点「导出销售明细」，保存 CSV，用 Excel 打开检查中文与金额。
6. **商品维护**：商品管理新增一个商品 → 编辑价格 → 下架 → 删除（刚创建且无销售记录的商品可以删除）。

---

## 10. 目录结构与规模

```
D:\CoffeePilot\               # 工程根目录（pom.xml 直接在此层）
├── pom.xml
├── run.bat
├── README.md
├── docs/                      # 运行截图
├── data/                      # 首次运行后生成，已加入 .gitignore
└── src/main/java/com/maisui/cafe/
    ├── Main.java
    ├── db/                    # Database、Seeder、DataException
    ├── model/                 # 8 个 record 模型
    ├── dao/                   # ProductDao、CategoryDao、OrderDao、StatsDao
    ├── service/               # CheckoutService、ProductService、ExportService
    └── ui/                    # MainFrame、Ui、ListTableModel
        ├── cashier/           # 收银台、商品卡片、收款弹窗
        ├── product/           # 商品管理、商品编辑弹窗
        ├── order/             # 订单记录
        └── stats/             # 经营统计、柱状图
```

- Java 源文件 33 个，约 3900 行（有效代码约 3400 行，其余为注释与空行）；
- 无前端资源文件、无第三方 UI 框架、无后端服务。

---

## 11. 验证情况

开发过程中做了两类验证：

**业务层冒烟测试（26 项）**

- 种子数据（6 分类 / 21 商品 / 30 天订单）与在售筛选；
- 商品新增、改价、补货、搜索、下架、删除；
- 会员 9 折金额、结账扣库存、订单明细写入；
- 现金不足、库存不足、重复退款、删除有销售记录商品等异常拦截；
- 统计按天补零、热销排行、CSV 文件生成与 BOM 表头。

**界面实机验证**

在虚拟显示器下启动真实窗口，用鼠标事件完整走通「切换四个页面 → 点选商品 → 会员折扣 → 现金收款弹窗 → 新增商品 → 补货」，确认无异常日志，布局无裁切。

---

## 12. 已知边界与可扩展方向

当前版本刻意保持单机单用户，以下能力未实现：

- 多终端并发收银、账号与权限、操作日志；
- 商品分类的增删改（分类目前由初始化数据提供）；
- 小票打印、扫码枪、钱箱等硬件对接；
- 会员档案、储值、优惠券，当前只有统一的 9 折开关；
- 数据备份/恢复与 Excel 直接导入。

后续可扩展：新增 `member` 表做会员等级与储值；新增 `supplier` 表管理进货；把统计扩展到分类占比饼图；增加数据库定时备份。

---

## 13. 界面截图

**收银台（含会员折扣与现金收款）**

![收银台](docs/screenshot-cashier.png)

**收款弹窗（现金找零）**

![收款](docs/screenshot-checkout.png)

**商品管理**

![商品管理](docs/screenshot-products.png)

**订单记录与退款**

![订单记录](docs/screenshot-orders.png)

**经营统计与图表**

![经营统计](docs/screenshot-stats.png)
