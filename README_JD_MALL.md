# 京东风格电子商务商城（Java IntelliJ IDEA + Uni-APP）

本项目基于开源项目 **[Mall4j (gz-yami/mall4j)](https://github.com/gz-yami/mall4j)** 进行二次开发与功能定制，完整覆盖以下六大核心需求：

## 一、六大核心功能对照表

| 需求模块 | 后端实现（Java Spring Boot / Maven） | 前端实现（Uni-APP Vue 3） |
| --- | --- | --- |
| **一、商品与商铺分类浏览** | `CategoryController`（商品分类）、`ShopBrowseController`（`/shop/industries`、`/shop/list`、`/shop/detail/{shopId}`） | `pages/category/category.vue`、`pages/shop-map/shop-map.vue`、`pages/shop-detail/shop-detail.vue` |
| **二、商品信息检索与排序** | `SearchController`（`/search/searchProdPage` 支持综合/销量/价格升降序）、`ShopBrowseController`（`/shop/prods` 店内检索与排序） | `pages/search-page/search-page.vue`、`pages/search-prod-show/search-prod-show.vue`、`pages/shop-detail/shop-detail.vue` |
| **三、购物车归集与增删改** | `ShopCartController`（按商铺归集商品、增/删/改数量、勾选结算） | `pages/basket/basket.vue` |
| **四、下单、微信付款、电子面单发快递公司** | `OrderController`（下单）、`PayController`（`/p/order/wxPay` 微信支付统一下单与沙箱/正式回调）、`ExpressDispatchController`（`/express/companies`、`/p/express/generateAndDispatch` 生成电子面单并派发给京东物流/顺丰/中通等快递公司）、`DeliveryController` | `pages/submit-order/submit-order.vue`、`pages/order-detail/order-detail.vue`、`pages/express-delivery/express-delivery.vue` |
| **五、分布式店铺与地图定位、导航** | `ShopBrowseController`（`/shop/nearby` 基于 Haversine 球面距离算法计算附近分布式门店，返回经纬度与距离） | `pages/shop-map/shop-map.vue`（`uni.getLocation` GPS定位、`<map>` 地图标点、一键调用 `uni.openLocation` / 高德地图导航） |
| **六、即时交互（图文 + 语音）问答** | `AiAssistantController`（`/ai/chat`、`/ai/history`、`/ai/config` 对接 OpenAI 兼容多模态大模型 API，默认适配阿里云通义千问 `qwen-omni-turbo`，支持图文识物、语音输入与语音播报，并结合商城数据库返回商品推荐卡片） | `pages/ai-chat/ai-chat.vue`（文字问答、拍照/相册传图识物、按住/点击录音语音提问、AI 语音朗读播报、可点击商品推荐卡片） |

---

## 二、本地开发与运行指南

### 1. 初始化数据库（MySQL 8.0+ & Redis）
1. 创建数据库 `yami_shops`，依次导入基础脚本和扩展脚本：
   - `db/yami_shop.sql`（Mall4j 基础表与测试商品）
   - `db/jd_mall_extension.sql`（分布式多商铺 GPS 坐标、京东物流、电子面单派单表 `tz_express_waybill`、图文语音客服表 `tz_ai_chat_message`）
2. 启动本地 Redis（默认 `127.0.0.1:6379`）。

### 2. 使用 IntelliJ IDEA 运行 Java 后端
1. 使用 **IntelliJ IDEA** 打开项目根目录 `pom.xml`（JDK 21 + Maven 3.9+）。
2. 检查 `yami-shop-api/src/main/resources/application-dev.yml` 中的 MySQL 用户名密码和 Redis 地址。
3. 运行 `com.yami.shop.api.ApiApplication`（默认端口 `8086`）。
4. 接口文档地址：`http://localhost:8086/swagger-ui/index.html`

### 3. 运行 Uni-APP 前端（H5 / 微信小程序 / App）
进入 `front-end/mall4uni` 目录：
```bash
pnpm install
# 运行 H5 预览
pnpm dev:h5
# 或运行微信小程序（编译后用微信开发者工具打开 dist/dev/mp-weixin）
pnpm dev:mp-weixin
```
也可直接使用 **HBuilderX** 导入 `front-end/mall4uni` 目录运行。

---

## 三、接入真实图文语音 API 与快递电子面单 API

在 `yami-shop-api/src/main/resources/application.yml` 中配置（也支持通过环境变量注入）：

```yaml
mall:
  # 第六项：图文语音多模态 AI 问答 API（默认兼容阿里云百炼通义千问 Qwen-Omni / OpenAI GPT-4o / 智谱 GLM-4V）
  ai:
    base-url: https://dashscope.aliyuncs.com/compatible-mode/v1
    api-key: ${MALL_AI_API_KEY:}        # 填入你的阿里云百炼 / OpenAI API Key 即可启用真实多模态大模型
    model: qwen-omni-turbo              # 支持同时输入文字 + 图片 + 语音并输出语音
    voice: Cherry

  # 第四项：快递公司电子面单派单 API（留空默认运行 SANDBOX 仿真派单，填入快递100/快递鸟接口即切换 LIVE 模式）
  express:
    api-url: ${MALL_EXPRESS_API_URL:}
    api-key: ${MALL_EXPRESS_API_KEY:}
    customer-code: ${MALL_EXPRESS_CUSTOMER_CODE:}
```
