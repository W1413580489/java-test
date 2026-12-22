package com.yami.shop.bean.app.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 分布式商铺与地图定位展示 DTO
 */
@Data
public class ShopMapDto {

    @Schema(description = "店铺ID")
    private Long shopId;

    @Schema(description = "店铺名称")
    private String shopName;

    @Schema(description = "店铺简介")
    private String intro;

    @Schema(description = "店铺公告")
    private String shopNotice;

    @Schema(description = "店铺行业分类ID(1数码家电 2生鲜超市 3服饰鞋包 4美妆个护 5家居日用)")
    private Integer shopIndustry;

    @Schema(description = "店铺行业分类名称")
    private String industryName;

    @Schema(description = "店长姓名")
    private String shopOwner;

    @Schema(description = "联系电话")
    private String tel;

    @Schema(description = "店铺纬度")
    private Double latitude;

    @Schema(description = "店铺经度")
    private Double longitude;

    @Schema(description = "店铺详细地址")
    private String shopAddress;

    @Schema(description = "省份")
    private String province;

    @Schema(description = "城市")
    private String city;

    @Schema(description = "区域")
    private String area;

    @Schema(description = "店铺Logo")
    private String shopLogo;

    @Schema(description = "营业时间")
    private String openTime;

    @Schema(description = "固定运费")
    private Double fixedFreight;

    @Schema(description = "满额包邮门槛")
    private Double fullFreeShipping;

    @Schema(description = "距离用户当前位置(公里)")
    private Double distanceKm;

    @Schema(description = "格式化距离文本(如 1.2km / 350m)")
    private String distanceText;
}
