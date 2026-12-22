# 京东风格电子商务商城 & 井字棋小游戏（Java IntelliJ IDEA + Uni-APP）

本仓库包含两个使用 **Java 21 + Spring Boot 4 + Maven + Vue 3 Uni-APP** 开发的教学演示项目，并提供**两个完全独立的在线交互演示入口**（免安装、浏览器直接点开体验）。

---

## 🌐 在线交互演示入口（免安装 · 浏览器直接访问）

> 为避免混淆，商城与小游戏已拆分为两个独立演示页面：

| 项目 | 在线演示入口（GitHub Pages） | 本地/仓库源码文件 |
| --- | --- | --- |
| **🛒 入口一：京东风格电子商务商城** | 👉 **[点此打开商城在线演示](https://w1413580489.github.io/java-test/mall-demo.html)** | [`docs/mall-demo.html`](docs/mall-demo.html) |
| **🎮 入口二：井字棋小游戏（Minimax AI）** | 👉 **[点此打开井字棋在线演示](https://w1413580489.github.io/java-test/tic-tac-toe-demo.html)** | [`docs/tic-tac-toe-demo.html`](docs/tic-tac-toe-demo.html) |
| **🏠 双项目演示导航主页** | 👉 **[打开演示导航页](https://w1413580489.github.io/java-test/)** | [`docs/index.html`](docs/index.html) |

---

## 一、京东风格电子商务商城（基于 Mall4j 二次开发）

完整覆盖六大核心电商业务模块：
1. **商品与商铺的分类浏览**：[`CategoryController`](yami-shop-api/src/main/java/com/yami/shop/api/controller/CategoryController.java)、[`ShopBrowseController`](yami-shop-api/src/main/java/com/yami/shop/api/controller/ShopBrowseController.java)、[`shop-detail.vue`](front-end/mall4uni/src/pages/shop-detail/shop-detail.vue)
2. **商品信息的检索、排序**：[`SearchController`](yami-shop-api/src/main/java/com/yami/shop/api/controller/SearchController.java)（全局检索与综合/销量/价格升降序）+ `/shop/prods`（店内检索与多维排序）
3. **购物车归集订单增删改**：[`ShopCartController`](yami-shop-api/src/main/java/com/yami/shop/api/controller/ShopCartController.java)、[`basket.vue`](front-end/mall4uni/src/pages/basket/basket.vue)（按商铺归集、增删改数量、勾选结算）
4. **下单、微信付款、生成电子面单发给快递公司**：[`PayController`](yami-shop-api/src/main/java/com/yami/shop/api/controller/PayController.java)（`/p/order/wxPay`）、[`ExpressDispatchController`](yami-shop-api/src/main/java/com/yami/shop/api/controller/ExpressDispatchController.java)（`/p/express/generateAndDispatch`）、[`order-detail.vue`](front-end/mall4uni/src/pages/order-detail/order-detail.vue)
5. **分布式店铺与地图定位、地图导航**：[`ShopBrowseController.nearbyShops`](yami-shop-api/src/main/java/com/yami/shop/api/controller/ShopBrowseController.java)（Haversine 距离算法）、[`shop-map.vue`](front-end/mall4uni/src/pages/shop-map/shop-map.vue)（GPS 定位、地图标点、一键导航）
6. **即时交互（图文 + 语音）问题问答**：[`AiAssistantController`](yami-shop-api/src/main/java/com/yami/shop/api/controller/AiAssistantController.java)（兼容阿里云通义千问 `qwen-omni-turbo` / OpenAI `gpt-4o` 多模态 API）、[`ai-chat.vue`](front-end/mall4uni/src/pages/ai-chat/ai-chat.vue)

> 详细数据库脚本、IntelliJ IDEA 启动步骤与多模态 API Key 配置见 [`README_JD_MALL.md`](README_JD_MALL.md)。

---

## 二、井字棋小游戏（同仓库 Java + Uni-APP）

- **Java Spring Boot 后端**：[`TicTacToeController`](yami-shop-api/src/main/java/com/yami/shop/api/controller/TicTacToeController.java)
  - `POST /game/tictactoe/new`：新建对局（支持 `PVE` 人机 / `PVP` 双人、`EASY` / `HARD` 难度、`X` / `O` 先后手）
  - `POST /game/tictactoe/move`：落子校验、胜负判定与 **Minimax 极小化极大最优算法**
  - `POST /game/tictactoe/undo`：悔棋
  - `GET /game/tictactoe/scoreboard`：战绩统计
- **Uni-APP 前端**：[`tic-tac-toe.vue`](front-end/mall4uni/src/pages/tic-tac-toe/tic-tac-toe.vue)（高对比度粗边框 3×3 棋盘、胜线高亮、离线兜底引擎）

---

## 三、本地开发快速启动

1. **后端（IntelliJ IDEA）**：导入根目录 `pom.xml`（JDK 21 + Maven 3.9+），导入 `db/yami_shop.sql` 和 `db/jd_mall_extension.sql`，启动 `com.yami.shop.api.ApiApplication`（端口 `8086`）。
2. **前端（Uni-APP / HBuilderX）**：进入 `front-end/mall4uni`，执行 `pnpm install && pnpm dev:h5`（或 `pnpm dev:mp-weixin`）。
