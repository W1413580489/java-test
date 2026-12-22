-- ============================================================================
-- JD-Style E-Commerce Mall Extension SQL (基于 Mall4j 开源商城二次开发扩展脚本)
-- 包含：
--   1. 分布式多商铺及经纬度地理坐标初始化数据（支持商铺分类浏览与地图定位导航）
--   2. 京东物流等主流快递公司配置
--   3. 电子面单与快递公司派单记录表 (tz_express_waybill)
--   4. 图文语音多模态智能客服问答记录表 (tz_ai_chat_message)
-- ============================================================================

USE `yami_shops`;

-- 1. 更新默认店铺坐标及行业分类，并新增分布式多区域实体/云仓店铺
UPDATE `tz_shop_detail`
SET `shop_name` = '京东自营数码旗舰店（广州番禺仓）',
    `intro` = '官方自营数码家电，211限时达，支持门店自提与同城极速配送',
    `shop_notice` = '全场满99元包邮，支持7天无理由退换货',
    `shop_industry` = 1,
    `shop_owner` = '陈店长',
    `tel` = '020-84720001',
    `shop_lat` = '23.059812',
    `shop_lng` = '113.389524',
    `shop_address` = '广东省广州市番禺区大学城北商业广场A栋101',
    `province` = '广东省',
    `city` = '广州市',
    `area` = '番禺区',
    `open_time` = '08:30 - 22:00',
    `shop_status` = 1,
    `fixed_freight` = 6.00,
    `full_free_shipping` = 99.00
WHERE `shop_id` = 1;

INSERT IGNORE INTO `tz_shop_detail` (
    `shop_id`, `shop_name`, `user_id`, `shop_type`, `intro`, `shop_notice`,
    `shop_industry`, `shop_owner`, `mobile`, `tel`, `shop_lat`, `shop_lng`,
    `shop_address`, `province`, `city`, `area`, `pca_code`, `shop_logo`,
    `shop_photos`, `open_time`, `shop_status`, `transport_type`, `fixed_freight`,
    `full_free_shipping`, `create_time`, `update_time`, `is_distribution`
) VALUES
(2, '京选生鲜超市（北京朝阳店）', 'shop_owner_002', 1, '新鲜蔬果、冷链肉禽、乳品烘焙，30分钟极速送达', '每日早8点新鲜上架',
 2, '王丽', '13800138002', '010-65510002', '39.921988', '116.443550',
 '北京市朝阳区朝阳门外大街18号丰联广场B1层', '北京市', '北京市', '朝阳区', '11/1101/110105',
 '2018/08/78a6a63cf02d4965912bc5047f49afa0.jpg', NULL, '07:30 - 22:30', 1, 1, 5.00, 59.00, NOW(), NOW(), 0),
(3, '潮流服饰品牌集合店（上海浦东店）', 'shop_owner_003', 1, '精选男女装、运动鞋服、轻奢配饰，支持线上下单线下试穿', '新品季满300减40',
 3, '林峰', '13800138003', '021-58880003', '31.235929', '121.501654',
 '上海市浦东新区陆家嘴环路168号正大广场3楼', '上海市', '上海市', '浦东新区', '31/3101/310115',
 '2018/08/78a6a63cf02d4965912bc5047f49afa0.jpg', NULL, '10:00 - 22:00', 1, 0, 0.00, 0.00, NOW(), NOW(), 0),
(4, '全球美妆护肤体验馆（深圳南山店）', 'shop_owner_004', 1, '正品美妆护肤、香氛彩妆，专业美容顾问在线答疑', '买赠小样礼盒',
 4, '周敏', '13800138004', '0755-26660004', '22.533320', '113.930410',
 '深圳市南山区深南大道9028号益田假日广场L1层', '广东省', '深圳市', '南山区', '44/4403/440305',
 '2018/08/78a6a63cf02d4965912bc5047f49afa0.jpg', NULL, '10:00 - 22:00', 1, 1, 8.00, 129.00, NOW(), NOW(), 0),
(5, '智慧家居生活馆（杭州西湖店）', 'shop_owner_005', 1, '全屋智能小家电、北欧极简家居百货、厨具寝具', '支持同城安装服务',
 5, '赵强', '13800138005', '0571-87000005', '30.259610', '120.130260',
 '杭州市西湖区延安路258号湖滨银泰in77 C区', '浙江省', '杭州市', '西湖区', '33/3301/330106',
 '2018/08/78a6a63cf02d4965912bc5047f49afa0.jpg', NULL, '09:30 - 22:00', 1, 1, 10.00, 199.00, NOW(), NOW(), 0),
(6, '西南数码极客体验店（成都高新店）', 'shop_owner_006', 1, '手机平板、笔记本电脑、外设潮玩、现场快修与以旧换新', '学生认证享专属折扣',
 1, '刘洋', '13800138006', '028-85110006', '30.570200', '104.064760',
 '成都市武侯区天府大道北段1700号环球中心E1层', '四川省', '成都市', '武侯区', '51/5101/510107',
 '2018/08/78a6a63cf02d4965912bc5047f49afa0.jpg', NULL, '09:30 - 21:30', 1, 0, 0.00, 0.00, NOW(), NOW(), 0);

-- 2. 补充京东物流到物流公司表
INSERT IGNORE INTO `tz_delivery` (`dvy_id`, `dvy_name`, `company_home_url`, `rec_time`, `modify_time`, `query_url`)
VALUES (30, '京东物流', 'https://www.jdl.com', NOW(), NOW(), 'https://www.kuaidi100.com/query?type=jd&postid={dvyFlowId}&id=11');

-- 3. 电子面单与快递公司派单记录表
CREATE TABLE IF NOT EXISTS `tz_express_waybill` (
  `waybill_id` bigint(20) unsigned NOT NULL AUTO_INCREMENT COMMENT '面单记录ID',
  `order_number` varchar(50) NOT NULL COMMENT '关联订单流水号',
  `dvy_id` bigint(20) unsigned NOT NULL COMMENT '快递公司ID',
  `dvy_name` varchar(50) NOT NULL COMMENT '快递公司名称',
  `dvy_code` varchar(32) DEFAULT NULL COMMENT '快递公司编码(如JD/SF/ZTO/YTO)',
  `waybill_no` varchar(64) NOT NULL COMMENT '电子面单快递单号',
  `sender_name` varchar(50) DEFAULT NULL COMMENT '寄件人/店铺名称',
  `sender_mobile` varchar(30) DEFAULT NULL COMMENT '寄件人电话',
  `sender_address` varchar(255) DEFAULT NULL COMMENT '寄件地址',
  `receiver_name` varchar(50) DEFAULT NULL COMMENT '收件人姓名',
  `receiver_mobile` varchar(30) DEFAULT NULL COMMENT '收件人电话',
  `receiver_address` varchar(255) DEFAULT NULL COMMENT '收件详细地址',
  `dispatch_status` tinyint(2) NOT NULL DEFAULT 1 COMMENT '派单状态(0待发送 1已发给快递公司 2已揽收 3运输中 4已签收)',
  `dispatch_mode` varchar(20) NOT NULL DEFAULT 'SANDBOX' COMMENT '派单模式(LIVE真实API / SANDBOX仿真沙箱)',
  `courier_response` text COMMENT '快递公司接口回执JSON',
  `tracking_json` text COMMENT '物流轨迹节点JSON',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`waybill_id`),
  UNIQUE KEY `uk_order_number` (`order_number`),
  KEY `idx_waybill_no` (`waybill_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='电子面单与快递公司派单表';

-- 4. 图文语音多模态智能客服问答记录表
CREATE TABLE IF NOT EXISTS `tz_ai_chat_message` (
  `msg_id` bigint(20) unsigned NOT NULL AUTO_INCREMENT COMMENT '消息ID',
  `session_id` varchar(64) NOT NULL COMMENT '会话ID',
  `user_id` varchar(64) DEFAULT NULL COMMENT '用户ID(游客可为空)',
  `role` varchar(16) NOT NULL COMMENT '角色(user / assistant)',
  `msg_type` varchar(16) NOT NULL DEFAULT 'text' COMMENT '消息类型(text / image / voice / multimodal)',
  `content` text COMMENT '文本内容或语音识别文本',
  `image_url` varchar(500) DEFAULT NULL COMMENT '图片地址或数据标识',
  `audio_url` varchar(500) DEFAULT NULL COMMENT '语音地址或TTS音频标识',
  `recommended_prod_ids` varchar(255) DEFAULT NULL COMMENT '关联推荐的商品ID列表(逗号分隔)',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`msg_id`),
  KEY `idx_session_id` (`session_id`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='多模态图文语音客服问答记录表';
