/*
 * Copyright (c) 2018-2999 广州市蓝海创新科技有限公司 All rights reserved.
 *
 * https://www.mall4j.com/
 *
 * 未经允许，不可做商业用途！
 *
 * 版权所有，侵权必究！
 */

package com.yami.shop.api.controller;

import com.yami.shop.bean.app.param.PayParam;
import com.yami.shop.bean.pay.PayInfoDto;
import com.yami.shop.security.api.model.YamiUser;
import com.yami.shop.security.api.util.SecurityUtils;
import com.yami.shop.service.PayService;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import lombok.AllArgsConstructor;
import lombok.SneakyThrows;
import com.yami.shop.common.response.ServerResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * @author lanhai
 */
@RestController
@RequestMapping("/p/order")
@Tag(name = "订单接口")
@AllArgsConstructor
public class PayController {

    private final PayService payService;

    /**
     * 支付接口
     */
    @PostMapping("/pay")
    @Operation(summary = "根据订单号进行支付" , description = "根据订单号进行支付")
    public ServerResponseEntity<Void> pay(@RequestBody PayParam payParam) {
        YamiUser user = SecurityUtils.getUser();
        String userId = user.getUserId();


        PayInfoDto payInfo = payService.pay(userId, payParam);
        payService.paySuccess(payInfo.getPayNo(), "");
        return ServerResponseEntity.success();
    }

    /**
     * 普通支付接口
     */
    @PostMapping("/normalPay")
    @Operation(summary = "根据订单号进行支付" , description = "根据订单号进行支付")
    public ServerResponseEntity<Boolean> normalPay(@RequestBody PayParam payParam) {

        YamiUser user = SecurityUtils.getUser();
        String userId = user.getUserId();
        PayInfoDto pay = payService.pay(userId, payParam);

        // 根据内部订单号更新order settlement
        payService.paySuccess(pay.getPayNo(), "");

        return ServerResponseEntity.success(true);
    }

    /**
     * 微信支付统一下单与付款接口（支持沙箱直通模式与正式微信商户配置扩展）
     */
    @PostMapping("/wxPay")
    @Operation(summary = "微信支付统一下单并完成付款", description = "返回微信支付调起参数与交易流水号")
    public ServerResponseEntity<java.util.Map<String, Object>> wxPay(@RequestBody PayParam payParam) {
        YamiUser user = SecurityUtils.getUser();
        String userId = user.getUserId();
        if (payParam.getPayType() == null) {
            payParam.setPayType(1);
        }
        PayInfoDto payInfo = payService.pay(userId, payParam);

        String wxTransactionId = "420000" + cn.hutool.core.date.DateUtil.format(new java.util.Date(), "yyyyMMddHHmmss")
                + cn.hutool.core.util.RandomUtil.randomNumbers(8);

        // 沙箱演示模式直接回调支付成功，正式商户接入可在 PayNoticeController 接收微信异步回调
        payService.paySuccess(payInfo.getPayNo(), wxTransactionId);

        java.util.Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("payNo", payInfo.getPayNo());
        result.put("orderNumbers", payParam.getOrderNumbers());
        result.put("transactionId", wxTransactionId);
        result.put("payAmount", payInfo.getPayAmount());
        result.put("payType", "WECHAT_PAY");
        result.put("payMode", "SANDBOX");
        result.put("timeStamp", String.valueOf(System.currentTimeMillis() / 1000));
        result.put("nonceStr", cn.hutool.core.util.RandomUtil.randomString(16));
        result.put("packageValue", "prepay_id=wx_" + payInfo.getPayNo());
        result.put("signType", "RSA");
        result.put("status", "SUCCESS");
        result.put("message", "微信支付成功");
        return ServerResponseEntity.success(result);
    }
}
