package com.yami.shop.bean.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * 电子面单与快递公司派单记录实体
 */
@Data
@TableName("tz_express_waybill")
public class ExpressWaybill implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long waybillId;

    /** 关联订单号 */
    private String orderNumber;

    /** 快递公司ID */
    private Long dvyId;

    /** 快递公司名称 */
    private String dvyName;

    /** 快递公司编码(如JD/SF/ZTO/YTO) */
    private String dvyCode;

    /** 电子面单快递单号 */
    private String waybillNo;

    /** 寄件人/店铺名称 */
    private String senderName;

    /** 寄件人电话 */
    private String senderMobile;

    /** 寄件地址 */
    private String senderAddress;

    /** 收件人姓名 */
    private String receiverName;

    /** 收件人电话 */
    private String receiverMobile;

    /** 收件详细地址 */
    private String receiverAddress;

    /** 派单状态(0待发送 1已发给快递公司 2已揽收 3运输中 4已签收) */
    private Integer dispatchStatus;

    /** 派单模式(LIVE真实API / SANDBOX仿真沙箱) */
    private String dispatchMode;

    /** 快递公司接口回执JSON */
    private String courierResponse;

    /** 物流轨迹节点JSON */
    private String trackingJson;

    private Date createTime;

    private Date updateTime;
}
