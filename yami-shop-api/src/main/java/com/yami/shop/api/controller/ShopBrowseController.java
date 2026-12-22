package com.yami.shop.api.controller;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yami.shop.bean.app.dto.ShopMapDto;
import com.yami.shop.bean.model.Product;
import com.yami.shop.bean.model.ShopDetail;
import com.yami.shop.common.exception.YamiShopBindException;
import com.yami.shop.common.response.ServerResponseEntity;
import com.yami.shop.service.ProductService;
import com.yami.shop.service.ShopDetailService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 分布式商铺分类浏览与LBS地图定位导航接口
 */
@RestController
@RequestMapping("/shop")
@Tag(name = "商铺分类浏览与地图定位接口")
@RequiredArgsConstructor
public class ShopBrowseController {

    private static final double EARTH_RADIUS_KM = 6371.0;

    private static final Map<Integer, String> INDUSTRY_MAP = new LinkedHashMap<>();

    static {
        INDUSTRY_MAP.put(0, "全部商铺");
        INDUSTRY_MAP.put(1, "数码家电");
        INDUSTRY_MAP.put(2, "生鲜超市");
        INDUSTRY_MAP.put(3, "服饰鞋包");
        INDUSTRY_MAP.put(4, "美妆个护");
        INDUSTRY_MAP.put(5, "家居日用");
    }

    private final ShopDetailService shopDetailService;
    private final ProductService productService;

    @GetMapping("/industries")
    @Operation(summary = "获取商铺行业分类列表")
    public ServerResponseEntity<List<Map<String, Object>>> listIndustries() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<Integer, String> entry : INDUSTRY_MAP.entrySet()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", entry.getKey());
            item.put("name", entry.getValue());
            result.add(item);
        }
        return ServerResponseEntity.success(result);
    }

    @GetMapping("/list")
    @Operation(summary = "分类浏览与检索分布式商铺列表", description = "支持按行业分类、城市、关键词检索，并可传入经纬度按距离排序")
    public ServerResponseEntity<List<ShopMapDto>> listShops(
            @Parameter(description = "行业分类ID(0或不传为全部)") @RequestParam(required = false) Integer industry,
            @Parameter(description = "城市名称") @RequestParam(required = false) String city,
            @Parameter(description = "商铺名称或地址关键词") @RequestParam(required = false) String keyword,
            @Parameter(description = "用户当前纬度") @RequestParam(required = false) Double lat,
            @Parameter(description = "用户当前经度") @RequestParam(required = false) Double lng,
            @Parameter(description = "排序方式: distance(距离优先) / default(默认)") @RequestParam(defaultValue = "default") String sortBy
    ) {
        LambdaQueryWrapper<ShopDetail> wrapper = new LambdaQueryWrapper<ShopDetail>()
                .eq(ShopDetail::getShopStatus, 1);

        if (industry != null && industry > 0) {
            wrapper.eq(ShopDetail::getShopIndustry, industry);
        }
        if (StrUtil.isNotBlank(city)) {
            wrapper.like(ShopDetail::getCity, city.trim());
        }
        if (StrUtil.isNotBlank(keyword)) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(ShopDetail::getShopName, kw)
                    .or().like(ShopDetail::getShopAddress, kw)
                    .or().like(ShopDetail::getIntro, kw));
        }

        List<ShopDetail> shops = shopDetailService.list(wrapper);
        List<ShopMapDto> dtoList = shops.stream()
                .map(shop -> toShopMapDto(shop, lat, lng))
                .collect(Collectors.toList());

        if ("distance".equalsIgnoreCase(sortBy) && lat != null && lng != null) {
            dtoList.sort(Comparator.comparing(
                    dto -> dto.getDistanceKm() == null ? Double.MAX_VALUE : dto.getDistanceKm()
            ));
        }
        return ServerResponseEntity.success(dtoList);
    }

    @GetMapping("/nearby")
    @Operation(summary = "LBS附近分布式店铺查询", description = "根据用户经纬度计算距离，返回附近商铺及地图标记信息")
    public ServerResponseEntity<List<ShopMapDto>> nearbyShops(
            @Parameter(description = "用户当前纬度") @RequestParam(defaultValue = "23.059812") Double lat,
            @Parameter(description = "用户当前经度") @RequestParam(defaultValue = "113.389524") Double lng,
            @Parameter(description = "搜索半径(公里)，<=0表示不限距离返回全国分布店铺") @RequestParam(defaultValue = "0") Double radiusKm,
            @Parameter(description = "行业分类ID") @RequestParam(required = false) Integer industry,
            @Parameter(description = "关键词") @RequestParam(required = false) String keyword
    ) {
        LambdaQueryWrapper<ShopDetail> wrapper = new LambdaQueryWrapper<ShopDetail>()
                .eq(ShopDetail::getShopStatus, 1);
        if (industry != null && industry > 0) {
            wrapper.eq(ShopDetail::getShopIndustry, industry);
        }
        if (StrUtil.isNotBlank(keyword)) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(ShopDetail::getShopName, kw)
                    .or().like(ShopDetail::getCity, kw)
                    .or().like(ShopDetail::getShopAddress, kw));
        }

        List<ShopMapDto> dtoList = shopDetailService.list(wrapper).stream()
                .map(shop -> toShopMapDto(shop, lat, lng))
                .filter(dto -> radiusKm == null || radiusKm <= 0 || (dto.getDistanceKm() != null && dto.getDistanceKm() <= radiusKm))
                .sorted(Comparator.comparing(dto -> dto.getDistanceKm() == null ? Double.MAX_VALUE : dto.getDistanceKm()))
                .collect(Collectors.toList());

        return ServerResponseEntity.success(dtoList);
    }

    @GetMapping("/detail/{shopId}")
    @Operation(summary = "获取店铺详情及热销商品")
    public ServerResponseEntity<Map<String, Object>> getShopDetail(
            @PathVariable Long shopId,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng
    ) {
        ShopDetail shop = shopDetailService.getById(shopId);
        if (shop == null) {
            throw new YamiShopBindException("商铺不存在");
        }
        ShopMapDto shopDto = toShopMapDto(shop, lat, lng);

        // 查询本店上架商品，若演示门店尚未单独录入商品则回退展示平台精选商品
        List<Product> products = productService.list(new LambdaQueryWrapper<Product>()
                .eq(Product::getShopId, shopId)
                .eq(Product::getStatus, 1)
                .orderByDesc(Product::getSoldNum)
                .last("LIMIT 20"));
        if (products.isEmpty()) {
            products = productService.list(new LambdaQueryWrapper<Product>()
                    .eq(Product::getStatus, 1)
                    .orderByDesc(Product::getSoldNum)
                    .last("LIMIT 12"));
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("shop", shopDto);
        resp.put("products", products);
        return ServerResponseEntity.success(resp);
    }

    @GetMapping("/prods")
    @Operation(summary = "按店铺浏览与排序商品", description = "支持店铺内商品检索、按销量/价格排序")
    public ServerResponseEntity<Page<Product>> listShopProducts(
            @RequestParam(required = false) Long shopId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String keyword,
            @Parameter(description = "排序: 0综合 1销量 2价格") @RequestParam(defaultValue = "0") Integer sort,
            @Parameter(description = "方向: 0升序 1降序") @RequestParam(defaultValue = "1") Integer orderBy,
            @RequestParam(defaultValue = "1") Long current,
            @RequestParam(defaultValue = "10") Long size
    ) {
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<Product>()
                .eq(Product::getStatus, 1);
        if (shopId != null && shopId > 0) {
            long count = productService.count(new LambdaQueryWrapper<Product>()
                    .eq(Product::getShopId, shopId)
                    .eq(Product::getStatus, 1));
            if (count > 0) {
                wrapper.eq(Product::getShopId, shopId);
            }
        }
        if (categoryId != null && categoryId > 0) {
            wrapper.eq(Product::getCategoryId, categoryId);
        }
        if (StrUtil.isNotBlank(keyword)) {
            wrapper.like(Product::getProdName, keyword.trim());
        }

        boolean asc = Integer.valueOf(0).equals(orderBy);
        if (Integer.valueOf(1).equals(sort)) {
            wrapper.orderBy(true, asc, Product::getSoldNum);
        } else if (Integer.valueOf(2).equals(sort)) {
            wrapper.orderBy(true, asc, Product::getPrice);
        } else {
            wrapper.orderByDesc(Product::getPutawayTime, Product::getSoldNum);
        }

        return ServerResponseEntity.success(productService.page(new Page<>(current, size), wrapper));
    }

    private ShopMapDto toShopMapDto(ShopDetail shop, Double userLat, Double userLng) {
        ShopMapDto dto = new ShopMapDto();
        dto.setShopId(shop.getShopId());
        dto.setShopName(shop.getShopName());
        dto.setIntro(shop.getIntro());
        dto.setShopNotice(shop.getShopNotice());
        dto.setShopIndustry(shop.getShopIndustry() == null ? 1 : shop.getShopIndustry());
        dto.setIndustryName(INDUSTRY_MAP.getOrDefault(dto.getShopIndustry(), "综合自营"));
        dto.setShopOwner(shop.getShopOwner());
        dto.setTel(shop.getTel());
        dto.setShopAddress(shop.getShopAddress());
        dto.setProvince(shop.getProvince());
        dto.setCity(shop.getCity());
        dto.setArea(shop.getArea());
        dto.setShopLogo(shop.getShopLogo());
        dto.setOpenTime(StrUtil.isNotBlank(shop.getOpenTime()) ? shop.getOpenTime() : "09:00 - 22:00");
        dto.setFixedFreight(shop.getFixedFreight() == null ? 0.0 : shop.getFixedFreight());
        dto.setFullFreeShipping(shop.getFullFreeShipping() == null ? 99.0 : shop.getFullFreeShipping());

        Double shopLat = parseDouble(shop.getShopLat());
        Double shopLng = parseDouble(shop.getShopLng());
        dto.setLatitude(shopLat);
        dto.setLongitude(shopLng);

        if (userLat != null && userLng != null && shopLat != null && shopLng != null) {
            double km = haversineKm(userLat, userLng, shopLat, shopLng);
            double rounded = BigDecimal.valueOf(km).setScale(2, RoundingMode.HALF_UP).doubleValue();
            dto.setDistanceKm(rounded);
            if (km < 1.0) {
                dto.setDistanceText(Math.round(km * 1000) + "m");
            } else {
                dto.setDistanceText(BigDecimal.valueOf(km).setScale(1, RoundingMode.HALF_UP) + "km");
            }
        }
        return dto;
    }

    private Double parseDouble(String val) {
        if (StrUtil.isBlank(val)) {
            return null;
        }
        try {
            return Double.parseDouble(val.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private double haversineKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_KM * c;
    }
}
