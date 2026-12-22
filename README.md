# Java Spring Boot + Uni-APP 教学项目集（京东风格商城 & 井字棋小游戏）

本仓库基于开源项目 **[Mall4j (`gz-yami/mall4j`)](https://github.com/gz-yami/mall4j)** 二次开发，采用 **Java 21 + Spring Boot 4 + Maven + MyBatis-Plus + Vue 3 Uni-APP** 架构，包含两个独立可演示项目：

1. **京东风格电子商务商城**（商品/商铺分类浏览、检索排序、购物车归集增删改、微信支付与电子面单发快递公司、分布式店铺地图定位导航、图文语音多模态智能问答）
2. **井字棋小游戏**（支持人机 Minimax 最优算法 & 双人同屏对战、先后手切换、悔棋、胜线高亮与计分板）

---

## 🌐 在线交互演示入口（免安装，电脑/手机浏览器直接打开）

两个项目的演示界面**完全独立**，点击下方对应入口即可体验（通过 GitHub Pages 托管于本仓库 `docs/` 目录）：

| 项目名称 | 在线交互演示入口 | 演示内容 |
| --- | --- | --- |
| **🏠 演示导航页** | 👉 **[打开在线演示导航中心](https://w1413580489.github.io/java-test/)** | 两个独立项目的统一入口页 |
| **🛒 京东风格电子商务商城** | 👉 **[进入商城在线演示](https://w1413580489.github.io/java-test/mall-demo.html)** | 商品/商铺分类、检索排序、购物车归集、微信支付、电子面单发快递、LBS 地图导航、图文语音智能客服 |
| **#️⃣ 井字棋小游戏** | 👉 **[进入井字棋在线演示](https://w1413580489.github.io/java-test/tictactoe-demo.html)** | 人机对战（简单 / 困难 Minimax 算法）、双人同屏对战、先手/后手、悔棋、高对比度棋盘与计分板 |

---

## 📦 项目一：京东风格电子商务商城

| 功能模块 | Java 后端接口 (`yami-shop-api`) | Uni-APP 前端页面 (`front-end/mall4uni`) |
| --- | --- | --- |
| **一、商品与商铺分类浏览** | `CategoryController`、`ShopBrowseController` (`/shop/industries`, `/shop/list`, `/shop/detail/{shopId}`) | `pages/category/category.vue`、`pages/shop-map/shop-map.vue`、`pages/shop-detail/shop-detail.vue` |
| **二、商品检索与多维排序** | `SearchController` (`/search/searchProdPage`)、`ShopBrowseController` (`/shop/prods`) | `pages/search-page/search-page.vue`、`pages/search-prod-show/search-prod-show.vue` |
| **三、购物车按商铺归集增删改** | `ShopCartController` | `pages/basket/basket.vue` |
| **四、下单、微信付款、电子面单发快递** | `OrderController`、`PayController` (`/p/order/wxPay`)、`ExpressDispatchController` (`/express/companies`, `/p/express/generateAndDispatch`)、`DeliveryController` | `pages/submit-order/submit-order.vue`、`pages/order-detail/order-detail.vue`、`pages/express-delivery/express-delivery.vue` |
| **五、分布式店铺与地图定位导航** | `ShopBrowseController` (`/shop/nearby` Haversine 球面距离计算) | `pages/shop-map/shop-map.vue` (`uni.getLocation` + `<map>` + `uni.openLocation`/高德导航) |
| **六、即时交互（图文语音）问答** | `AiAssistantController` (`/ai/chat`, `/ai/history`, `/ai/config`，对接阿里云通义千问 `qwen-omni-turbo` / OpenAI `gpt-4o` 等多模态 API) | `pages/ai-chat/ai-chat.vue`（文字、拍照传图识物、语音输入与语音播报、商品卡片） |

---

## 🎮 项目二：井字棋小游戏（同仓库同框架）

- **Java 后端**：`yami-shop-api/src/main/java/com/yami/shop/api/controller/TicTacToeController.java`
  - `POST /game/tictactoe/new`（创建 PVE/PVP 对局，支持 `EASY`/`HARD` 难度与 `X`/`O` 先后手）
  - `POST /game/tictactoe/move`（落子校验、胜负与胜线判定、Minimax AI 自动应答）
  - `POST /game/tictactoe/undo`（悔棋）
  - `GET /game/tictactoe/state` & `GET /game/tictactoe/scoreboard`（状态与全局战绩统计）
- **Uni-APP 前端**：`front-end/mall4uni/src/pages/tic-tac-toe/tic-tac-toe.vue`（已注册在 `pages.json` 并接入首页快捷入口）

---

## 🚀 本地开发运行说明（IntelliJ IDEA + Uni-APP）

详细数据库初始化脚本（`db/yami_shop.sql` + `db/jd_mall_extension.sql`）、IntelliJ IDEA 启动步骤以及多模态 AI / 快递 API Key 配置请见 [README_JD_MALL.md](./README_JD_MALL.md)。
