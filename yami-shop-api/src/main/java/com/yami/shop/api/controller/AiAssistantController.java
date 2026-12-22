package com.yami.shop.api.controller;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yami.shop.bean.model.AiChatMessage;
import com.yami.shop.bean.model.Product;
import com.yami.shop.bean.model.ShopDetail;
import com.yami.shop.common.response.ServerResponseEntity;
import com.yami.shop.common.util.Json;
import com.yami.shop.dao.AiChatMessageMapper;
import com.yami.shop.service.ProductService;
import com.yami.shop.service.ShopDetailService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 即时交互（图文语音多模态）智能问答客服接口
 *
 * 默认对接 OpenAI 兼容协议的多模态大模型 API（如阿里云百炼通义千问 qwen-omni-turbo / qwen-vl-plus、
 * 智谱 GLM-4V、OpenAI GPT-4o），同时支持图文与语音输入输出。
 */
@Slf4j
@RestController
@RequestMapping("/ai")
@Tag(name = "图文语音即时问答接口")
@RequiredArgsConstructor
public class AiAssistantController {

    private final ProductService productService;
    private final ShopDetailService shopDetailService;
    private final AiChatMessageMapper aiChatMessageMapper;

    @Value("${mall.ai.base-url:https://dashscope.aliyuncs.com/compatible-mode/v1}")
    private String aiBaseUrl;

    @Value("${mall.ai.api-key:}")
    private String aiApiKey;

    @Value("${mall.ai.model:qwen-omni-turbo}")
    private String aiModel;

    @Value("${mall.ai.voice:Cherry}")
    private String aiVoice;

    @GetMapping("/config")
    @Operation(summary = "获取多模态AI客服配置状态")
    public ServerResponseEntity<Map<String, Object>> getConfig() {
        Map<String, Object> config = new LinkedHashMap<>();
        config.put("provider", "OpenAI-Compatible Multimodal API (Qwen-Omni / GPT-4o / GLM-4V)");
        config.put("baseUrl", aiBaseUrl);
        config.put("model", aiModel);
        config.put("liveApiConfigured", StrUtil.isNotBlank(aiApiKey));
        config.put("supportedModalities", List.of("text", "image", "voice"));
        return ServerResponseEntity.success(config);
    }

    @GetMapping("/history")
    @Operation(summary = "获取会话历史消息")
    public ServerResponseEntity<List<AiChatMessage>> getHistory(@RequestParam("sessionId") String sessionId) {
        if (StrUtil.isBlank(sessionId)) {
            return ServerResponseEntity.success(List.of());
        }
        try {
            List<AiChatMessage> list = aiChatMessageMapper.selectList(
                    new LambdaQueryWrapper<AiChatMessage>()
                            .eq(AiChatMessage::getSessionId, sessionId)
                            .orderByAsc(AiChatMessage::getCreateTime)
                            .last("LIMIT 50")
            );
            return ServerResponseEntity.success(list);
        } catch (Exception e) {
            log.warn("Failed to query tz_ai_chat_message (table may not be initialized yet): {}", e.getMessage());
            return ServerResponseEntity.success(List.of());
        }
    }

    @PostMapping("/chat")
    @Operation(summary = "图文语音多模态即时问答", description = "支持纯文本、图片+文字、语音录音/语音转文字问答，并返回AI回复、语音播报数据及关联商品推荐卡片")
    public ServerResponseEntity<Map<String, Object>> chat(@RequestBody ChatRequest req) {
        String sessionId = StrUtil.isNotBlank(req.getSessionId()) ? req.getSessionId() : IdUtil.fastSimpleUUID();
        String userText = StrUtil.isNotBlank(req.getMessage()) ? req.getMessage().trim()
                : StrUtil.nullToEmpty(req.getVoiceText()).trim();
        boolean hasImage = StrUtil.isNotBlank(req.getImageBase64()) || StrUtil.isNotBlank(req.getImageUrl());
        boolean hasAudio = StrUtil.isNotBlank(req.getAudioBase64());

        String msgType = resolveMsgType(req.getMsgType(), hasImage, hasAudio);
        if (StrUtil.isBlank(userText) && !hasImage && !hasAudio) {
            userText = "你好，请介绍一下商城的特色功能和热门商品";
        }

        // 1. 从数据库检索关联商品和店铺作为实时上下文（RAG-lite）
        List<Product> relatedProducts = searchRelatedProducts(userText);
        List<ShopDetail> activeShops = shopDetailService.list(
                new LambdaQueryWrapper<ShopDetail>().eq(ShopDetail::getShopStatus, 1).last("LIMIT 6")
        );

        // 2. 持久化用户消息
        saveMessageSafely(sessionId, req.getUserId(), "user", msgType,
                StrUtil.isNotBlank(userText) ? userText : (hasImage ? "[发送了一张商品图片]" : "[发送了一段语音消息]"),
                hasImage ? (StrUtil.isNotBlank(req.getImageUrl()) ? req.getImageUrl() : "[inline-image]") : null,
                hasAudio ? "[inline-audio]" : null,
                null);

        // 3. 调用真实多模态 API（若已配置 api-key），否则走智能本地商城兜底引擎
        String replyText;
        String replyAudioBase64 = null;
        String mode;

        if (StrUtil.isNotBlank(aiApiKey)) {
            MultimodalResult apiResult = callLiveMultimodalApi(req, userText, relatedProducts, activeShops);
            if (apiResult != null && StrUtil.isNotBlank(apiResult.getReplyText())) {
                replyText = apiResult.getReplyText();
                replyAudioBase64 = apiResult.getAudioBase64();
                mode = "LIVE_MULTIMODAL_API";
            } else {
                replyText = buildLocalSmartReply(userText, hasImage, hasAudio, relatedProducts, activeShops);
                mode = "FALLBACK_AFTER_API_ERROR";
            }
        } else {
            replyText = buildLocalSmartReply(userText, hasImage, hasAudio, relatedProducts, activeShops);
            mode = "DEMO_LOCAL_SMART";
        }

        String prodIds = relatedProducts.stream()
                .map(p -> String.valueOf(p.getProdId()))
                .collect(Collectors.joining(","));

        // 4. 持久化助手回复
        saveMessageSafely(sessionId, req.getUserId(), "assistant",
                StrUtil.isNotBlank(replyAudioBase64) ? "multimodal" : "text",
                replyText, null, StrUtil.isNotBlank(replyAudioBase64) ? "[tts-audio]" : null, prodIds);

        // 5. 组装前端展示结构（含图文商品卡片与语音播报字段）
        List<Map<String, Object>> productCards = relatedProducts.stream().map(p -> {
            Map<String, Object> card = new LinkedHashMap<>();
            card.put("prodId", p.getProdId());
            card.put("prodName", p.getProdName());
            card.put("price", p.getPrice());
            card.put("pic", p.getPic());
            card.put("soldNum", p.getSoldNum());
            return card;
        }).collect(Collectors.toList());

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("sessionId", sessionId);
        resp.put("mode", mode);
        resp.put("model", aiModel);
        resp.put("reply", replyText);
        resp.put("audioBase64", replyAudioBase64);
        resp.put("products", productCards);
        resp.put("time", DateUtil.now());
        return ServerResponseEntity.success(resp);
    }

    @SuppressWarnings("unchecked")
    private MultimodalResult callLiveMultimodalApi(
            ChatRequest req,
            String userText,
            List<Product> products,
            List<ShopDetail> shops
    ) {
        try {
            String endpoint = aiBaseUrl.endsWith("/") ? aiBaseUrl + "chat/completions" : aiBaseUrl + "/chat/completions";

            StringBuilder systemPrompt = new StringBuilder();
            systemPrompt.append("你是类似京东的自营与多商户综合电商平台的智能客服助手，支持图文识物与语音问答。");
            systemPrompt.append("请用简洁、热情、专业的中文回答用户的商品咨询、比价、下单、微信支付、快递派单、门店定位导航及售后问题。\n");
            if (!products.isEmpty()) {
                systemPrompt.append("当前商城相关在售商品：\n");
                for (Product p : products) {
                    systemPrompt.append("- [ID:").append(p.getProdId()).append("] ")
                            .append(p.getProdName()).append("，价格：¥").append(p.getPrice())
                            .append("，销量：").append(p.getSoldNum()).append("\n");
                }
            }
            if (!shops.isEmpty()) {
                systemPrompt.append("当前商城分布式线下/云仓门店：\n");
                for (ShopDetail s : shops) {
                    systemPrompt.append("- ").append(s.getShopName())
                            .append("（").append(StrUtil.nullToEmpty(s.getCity())).append(" ")
                            .append(StrUtil.nullToEmpty(s.getShopAddress())).append("）\n");
                }
            }

            List<Map<String, Object>> userContentParts = new ArrayList<>();
            if (StrUtil.isNotBlank(userText)) {
                userContentParts.add(Map.of("type", "text", "text", userText));
            } else {
                userContentParts.add(Map.of("type", "text", "text", "请结合我发送的图片或语音内容为我解答并推荐合适的商城商品。"));
            }

            if (StrUtil.isNotBlank(req.getImageBase64())) {
                String dataUri = req.getImageBase64().startsWith("data:")
                        ? req.getImageBase64()
                        : "data:image/jpeg;base64," + req.getImageBase64();
                userContentParts.add(Map.of("type", "image_url", "image_url", Map.of("url", dataUri)));
            } else if (StrUtil.isNotBlank(req.getImageUrl())) {
                userContentParts.add(Map.of("type", "image_url", "image_url", Map.of("url", req.getImageUrl())));
            }

            if (StrUtil.isNotBlank(req.getAudioBase64())) {
                String cleanAudio = req.getAudioBase64();
                if (cleanAudio.contains(",")) {
                    cleanAudio = cleanAudio.substring(cleanAudio.indexOf(',') + 1);
                }
                String fmt = StrUtil.blankToDefault(req.getAudioFormat(), "mp3");
                userContentParts.add(Map.of(
                        "type", "input_audio",
                        "input_audio", Map.of("data", cleanAudio, "format", fmt)
                ));
            }

            List<Map<String, Object>> messages = new ArrayList<>();
            messages.add(Map.of("role", "system", "content", systemPrompt.toString()));
            messages.add(Map.of("role", "user", "content", userContentParts));

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", aiModel);
            body.put("messages", messages);
            body.put("temperature", 0.7);
            if (Boolean.TRUE.equals(req.getEnableVoiceReply()) && aiModel.toLowerCase().contains("omni")) {
                body.put("modalities", List.of("text", "audio"));
                body.put("audio", Map.of("voice", aiVoice, "format", "wav"));
            }

            HttpResponse response = HttpRequest.post(endpoint)
                    .header("Authorization", "Bearer " + aiApiKey)
                    .header("Content-Type", "application/json")
                    .body(Json.toJsonString(body))
                    .timeout(25000)
                    .execute();

            if (!response.isOk()) {
                log.warn("Multimodal API returned HTTP {}: {}", response.getStatus(), response.body());
                return null;
            }

            Map<String, Object> parsed = Json.parseObject(response.body(), Map.class);
            if (parsed == null || !(parsed.get("choices") instanceof List<?> choices) || choices.isEmpty()) {
                return null;
            }
            Object firstChoice = choices.get(0);
            if (!(firstChoice instanceof Map<?, ?> choiceMap)) {
                return null;
            }
            Object msgObj = choiceMap.get("message");
            if (!(msgObj instanceof Map<?, ?> msgMap)) {
                return null;
            }

            MultimodalResult res = new MultimodalResult();
            Object contentObj = msgMap.get("content");
            res.setReplyText(contentObj != null ? String.valueOf(contentObj) : "");
            Object audioObj = msgMap.get("audio");
            if (audioObj instanceof Map<?, ?> audioMap && audioMap.get("data") != null) {
                res.setAudioBase64(String.valueOf(audioMap.get("data")));
            }
            return res;
        } catch (Exception e) {
            log.warn("Failed to invoke multimodal AI API: {}", e.getMessage());
            return null;
        }
    }

    private String buildLocalSmartReply(
            String userText,
            boolean hasImage,
            boolean hasAudio,
            List<Product> products,
            List<ShopDetail> shops
    ) {
        StringBuilder sb = new StringBuilder();
        if (hasImage) {
            sb.append("【图文识物已接收】我已收到您上传的商品图片");
            if (StrUtil.isNotBlank(userText)) {
                sb.append("并结合您的问题「").append(userText).append("」进行了分析");
            }
            sb.append("。为您匹配到商城内以下高口碑同款/相关商品，点击下方卡片可直接查看详情与规格：\n");
        } else if (hasAudio) {
            sb.append("【语音交互已接收】我已收到您的语音提问");
            if (StrUtil.isNotBlank(userText)) {
                sb.append("（语音转写：").append(userText).append("）");
            }
            sb.append("。\n");
        }

        String lower = StrUtil.nullToEmpty(userText).toLowerCase();
        if (lower.contains("门店") || lower.contains("店铺") || lower.contains("附近") || lower.contains("地图") || lower.contains("导航")) {
            sb.append("本商城支持分布式多门店浏览与LBS地图定位导航，当前营业门店包括：");
            String shopNames = shops.stream().map(ShopDetail::getShopName).collect(Collectors.joining("、"));
            sb.append(StrUtil.blankToDefault(shopNames, "广州番禺仓、北京朝阳店、上海浦东店、深圳南山店"));
            sb.append("。您可以在「附近商铺」地图页一键开启导航前往。\n");
        } else if (lower.contains("快递") || lower.contains("物流") || lower.contains("发货") || lower.contains("面单")) {
            sb.append("下单并完成微信支付后，您可以在「订单详情」页面选择京东物流、顺丰、中通、圆通等快递公司，一键生成电子面单并自动派发给快递公司，实时查看物流轨迹。\n");
        } else if (lower.contains("支付") || lower.contains("微信") || lower.contains("下单") || lower.contains("购物车")) {
            sb.append("商城支持按店铺归集购物车商品（增/删/改数量与批量结算），下单后支持微信支付一键付款。\n");
        } else if (!hasImage) {
            sb.append("您好！我是智能导购与售后客服，支持文字、拍照传图识物以及语音提问。");
            if (!products.isEmpty()) {
                sb.append("根据您的需求，为您精选了以下在售好物：\n");
            } else {
                sb.append("您可以直接告诉我想要的商品、预算，或发送商品图片/语音提问！\n");
            }
        }

        if (!products.isEmpty()) {
            for (int i = 0; i < Math.min(3, products.size()); i++) {
                Product p = products.get(i);
                sb.append(i + 1).append(". ").append(p.getProdName())
                        .append("（¥").append(p.getPrice()).append("，已售").append(p.getSoldNum()).append("件）\n");
            }
        }
        sb.append("\n（提示：当前为内置智能导购模式；在后端 application.yml 配置 mall.ai.api-key 即可切换阿里云通义千问 Qwen-Omni / OpenAI GPT-4o 实时图文语音大模型 API。）");
        return sb.toString();
    }

    private List<Product> searchRelatedProducts(String query) {
        if (StrUtil.isNotBlank(query)) {
            String[] tokens = query.replaceAll("[，。？！、,.?!\\s]+", " ").trim().split(" ");
            for (String token : tokens) {
                if (token.length() >= 2) {
                    List<Product> matched = productService.list(new LambdaQueryWrapper<Product>()
                            .eq(Product::getStatus, 1)
                            .like(Product::getProdName, token)
                            .orderByDesc(Product::getSoldNum)
                            .last("LIMIT 3"));
                    if (!matched.isEmpty()) {
                        return matched;
                    }
                }
            }
        }
        return productService.list(new LambdaQueryWrapper<Product>()
                .eq(Product::getStatus, 1)
                .orderByDesc(Product::getSoldNum)
                .last("LIMIT 3"));
    }

    private String resolveMsgType(String explicit, boolean hasImage, boolean hasAudio) {
        if (StrUtil.isNotBlank(explicit)) {
            return explicit;
        }
        if (hasImage && hasAudio) {
            return "multimodal";
        }
        if (hasImage) {
            return "image";
        }
        if (hasAudio) {
            return "voice";
        }
        return "text";
    }

    private void saveMessageSafely(
            String sessionId,
            String userId,
            String role,
            String msgType,
            String content,
            String imageUrl,
            String audioUrl,
            String prodIds
    ) {
        try {
            AiChatMessage msg = new AiChatMessage();
            msg.setSessionId(sessionId);
            msg.setUserId(userId);
            msg.setRole(role);
            msg.setMsgType(msgType);
            msg.setContent(content);
            msg.setImageUrl(imageUrl);
            msg.setAudioUrl(audioUrl);
            msg.setRecommendedProdIds(prodIds);
            msg.setCreateTime(new Date());
            aiChatMessageMapper.insert(msg);
        } catch (Exception e) {
            log.debug("Skip persisting AI chat message: {}", e.getMessage());
        }
    }

    @Data
    public static class ChatRequest {
        private String sessionId;
        private String userId;
        private String msgType;
        private String message;
        private String voiceText;
        private String imageUrl;
        private String imageBase64;
        private String audioBase64;
        private String audioFormat;
        private Boolean enableVoiceReply;
    }

    @Data
    private static class MultimodalResult {
        private String replyText;
        private String audioBase64;
    }
}
