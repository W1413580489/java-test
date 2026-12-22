<template>
  <view class="shop-map-page">
    <!-- 顶部京东红搜索栏 -->
    <view class="top-bar">
      <view class="search-box">
        <input
          v-model="keyword"
          class="search-input"
          placeholder="搜索分布式商铺名称、城市或地址"
          confirm-type="search"
          @confirm="loadNearbyShops"
        >
        <view
          class="search-btn"
          @tap="loadNearbyShops"
        >
          搜索
        </view>
      </view>
      <view
        class="loc-btn"
        @tap="relocateUser"
      >
        定位
      </view>
    </view>

    <!-- 商铺行业分类横向筛选 -->
    <scroll-view
      scroll-x
      class="industry-scroll"
    >
      <view class="industry-list">
        <view
          v-for="item in industries"
          :key="item.id"
          class="industry-chip"
          :class="{ active: selectedIndustry === item.id }"
          @tap="selectIndustry(item.id)"
        >
          {{ item.name }}
        </view>
      </view>
    </scroll-view>

    <!-- LBS 地图视图 -->
    <view class="map-wrapper">
      <map
        id="shopMap"
        class="shop-map"
        :latitude="mapCenter.latitude"
        :longitude="mapCenter.longitude"
        :scale="mapScale"
        :markers="mapMarkers"
        :show-location="true"
        @markertap="onMarkerTap"
      />
      <view class="loc-banner">
        <text class="loc-text">
          当前坐标：{{ userLoc.latitude.toFixed(4) }}, {{ userLoc.longitude.toFixed(4) }}（共 {{ shops.length }} 家分布式门店）
        </text>
      </view>
    </view>

    <!-- 分布式商铺列表 -->
    <view class="shop-list">
      <view
        v-for="shop in shops"
        :key="shop.shopId"
        class="shop-card"
        :class="{ highlighted: activeShopId === shop.shopId }"
        @tap="focusShop(shop)"
      >
        <view class="shop-header">
          <view class="shop-title-row">
            <text class="industry-tag">
              {{ shop.industryName }}
            </text>
            <text class="shop-name">
              {{ shop.shopName }}
            </text>
          </view>
          <text
            v-if="shop.distanceText"
            class="distance-badge"
          >
            距您 {{ shop.distanceText }}
          </text>
        </view>

        <view class="shop-intro">
          {{ shop.intro }}
        </view>
        <view class="shop-meta">
          <text>地址：{{ shop.shopAddress }}</text>
        </view>
        <view class="shop-meta">
          <text>营业时间：{{ shop.openTime }} ｜ 电话：{{ shop.tel || '400-606-5500' }}</text>
        </view>

        <view class="shop-actions">
          <view
            class="btn-outline"
            @tap.stop="navigateToShop(shop)"
          >
            地图导航
          </view>
          <view
            class="btn-primary"
            @tap.stop="openShopDetail(shop)"
          >
            进店逛逛
          </view>
        </view>
      </view>

      <view
        v-if="!loading && shops.length === 0"
        class="empty-tip"
      >
        暂无符合条件的分布式商铺
      </view>
    </view>
  </view>
</template>

<script setup>
const industries = ref([
  { id: 0, name: '全部商铺' },
  { id: 1, name: '数码家电' },
  { id: 2, name: '生鲜超市' },
  { id: 3, name: '服饰鞋包' },
  { id: 4, name: '美妆个护' },
  { id: 5, name: '家居日用' }
])
const selectedIndustry = ref(0)
const keyword = ref('')
const loading = ref(false)
const shops = ref([])
const activeShopId = ref(null)

// 默认中心坐标（广州番禺），进入页面自动尝试获取用户真实GPS定位
const userLoc = ref({
  latitude: 23.059812,
  longitude: 113.389524
})
const mapCenter = ref({
  latitude: 23.059812,
  longitude: 113.389524
})
const mapScale = ref(11)

const mapMarkers = computed(() => {
  return shops.value
    .filter(s => s.latitude && s.longitude)
    .map(s => ({
      id: Number(s.shopId),
      latitude: Number(s.latitude),
      longitude: Number(s.longitude),
      title: s.shopName,
      width: 28,
      height: 28,
      callout: {
        content: `${s.shopName}${s.distanceText ? ' (' + s.distanceText + ')' : ''}`,
        color: '#222222',
        fontSize: 12,
        borderRadius: 6,
        bgColor: '#ffffff',
        padding: 6,
        display: activeShopId.value === s.shopId ? 'ALWAYS' : 'BYCLICK'
      }
    }))
})

onLoad(() => {
  loadIndustries()
  relocateUser()
})

const loadIndustries = () => {
  http.request({
    url: '/shop/industries',
    method: 'GET',
    dontTrunLogin: true
  }).then(({ data }) => {
    if (Array.isArray(data) && data.length > 0) {
      industries.value = data
    }
  }).catch(() => {})
}

const relocateUser = () => {
  uni.getLocation({
    type: 'gcj02',
    success: (res) => {
      userLoc.value = {
        latitude: res.latitude,
        longitude: res.longitude
      }
      mapCenter.value = {
        latitude: res.latitude,
        longitude: res.longitude
      }
      loadNearbyShops()
    },
    fail: () => {
      loadNearbyShops()
    }
  })
}

const selectIndustry = (id) => {
  selectedIndustry.value = id
  loadNearbyShops()
}

const loadNearbyShops = () => {
  loading.value = true
  http.request({
    url: '/shop/nearby',
    method: 'GET',
    dontTrunLogin: true,
    data: {
      lat: userLoc.value.latitude,
      lng: userLoc.value.longitude,
      radiusKm: 0,
      industry: selectedIndustry.value,
      keyword: keyword.value
    }
  }).then(({ data }) => {
    shops.value = data || []
    if (shops.value.length > 0 && shops.value[0].latitude && shops.value[0].longitude) {
      activeShopId.value = shops.value[0].shopId
      mapCenter.value = {
        latitude: Number(shops.value[0].latitude),
        longitude: Number(shops.value[0].longitude)
      }
    }
  }).finally(() => {
    loading.value = false
  })
}

const focusShop = (shop) => {
  activeShopId.value = shop.shopId
  if (shop.latitude && shop.longitude) {
    mapCenter.value = {
      latitude: Number(shop.latitude),
      longitude: Number(shop.longitude)
    }
    mapScale.value = 14
  }
}

const onMarkerTap = (e) => {
  const markerId = e.detail?.markerId
  const found = shops.value.find(s => Number(s.shopId) === Number(markerId))
  if (found) {
    focusShop(found)
  }
}

/**
 * 地图导航：小程序/App 调用原生 uni.openLocation，H5 端跳转高德地图网页导航
 */
const navigateToShop = (shop) => {
  if (!shop.latitude || !shop.longitude) {
    uni.showToast({ title: '该门店暂无经纬度坐标', icon: 'none' })
    return
  }
  const lat = Number(shop.latitude)
  const lng = Number(shop.longitude)
  // #ifdef H5
  const amapUrl = `https://uri.amap.com/navigation?to=${lng},${lat},${encodeURIComponent(shop.shopName)}&mode=car&coordinate=gaode&callnative=1`
  window.open(amapUrl, '_blank')
  // #endif
  // #ifndef H5
  uni.openLocation({
    latitude: lat,
    longitude: lng,
    name: shop.shopName,
    address: shop.shopAddress || '',
    scale: 16
  })
  // #endif
}

const openShopDetail = (shop) => {
  uni.navigateTo({
    url: `/pages/shop-detail/shop-detail?shopId=${shop.shopId}&lat=${userLoc.value.latitude}&lng=${userLoc.value.longitude}`
  })
}
</script>

<style scoped lang="scss">
.shop-map-page {
  min-height: 100vh;
  background: #f5f5f5;
  padding-bottom: 40rpx;
}

.top-bar {
  display: flex;
  align-items: center;
  padding: 20rpx 24rpx;
  background: #e4393c;
  gap: 16rpx;
}

.search-box {
  flex: 1;
  display: flex;
  align-items: center;
  background: #ffffff;
  border-radius: 36rpx;
  padding: 8rpx 12rpx 8rpx 24rpx;
}

.search-input {
  flex: 1;
  font-size: 26rpx;
  color: #333;
}

.search-btn {
  background: #e4393c;
  color: #fff;
  font-size: 24rpx;
  padding: 10rpx 24rpx;
  border-radius: 30rpx;
}

.loc-btn {
  color: #fff;
  font-size: 26rpx;
  padding: 10rpx 18rpx;
  border: 1px solid rgba(255, 255, 255, 0.7);
  border-radius: 30rpx;
}

.industry-scroll {
  background: #fff;
  white-space: nowrap;
  border-bottom: 1px solid #eee;
}

.industry-list {
  display: inline-flex;
  padding: 18rpx 24rpx;
  gap: 16rpx;
}

.industry-chip {
  padding: 10rpx 26rpx;
  font-size: 26rpx;
  color: #555;
  background: #f2f3f5;
  border-radius: 30rpx;
}

.industry-chip.active {
  background: #fdebec;
  color: #e4393c;
  font-weight: 600;
}

.map-wrapper {
  position: relative;
  background: #fff;
}

.shop-map {
  width: 100%;
  height: 440rpx;
}

.loc-banner {
  padding: 12rpx 24rpx;
  background: #fff7f7;
  border-top: 1px solid #f5dada;
}

.loc-text {
  font-size: 22rpx;
  color: #8c2f32;
}

.shop-list {
  padding: 20rpx 24rpx;
}

.shop-card {
  background: #fff;
  border-radius: 16rpx;
  padding: 24rpx;
  margin-bottom: 20rpx;
  box-shadow: 0 4rpx 14rpx rgba(0, 0, 0, 0.04);
  border: 2rpx solid transparent;
}

.shop-card.highlighted {
  border-color: #e4393c;
}

.shop-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12rpx;
  margin-bottom: 10rpx;
}

.shop-title-row {
  flex: 1;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10rpx;
}

.industry-tag {
  background: #e4393c;
  color: #fff;
  font-size: 20rpx;
  padding: 4rpx 12rpx;
  border-radius: 8rpx;
}

.shop-name {
  font-size: 30rpx;
  font-weight: 600;
  color: #222;
}

.distance-badge {
  font-size: 22rpx;
  color: #e4393c;
  background: #fdebec;
  padding: 6rpx 14rpx;
  border-radius: 20rpx;
  white-space: nowrap;
}

.shop-intro {
  font-size: 24rpx;
  color: #666;
  margin-bottom: 10rpx;
}

.shop-meta {
  font-size: 22rpx;
  color: #888;
  margin-bottom: 6rpx;
}

.shop-actions {
  display: flex;
  justify-content: flex-end;
  gap: 16rpx;
  margin-top: 18rpx;
}

.btn-outline {
  padding: 12rpx 28rpx;
  font-size: 24rpx;
  color: #e4393c;
  border: 1px solid #e4393c;
  border-radius: 30rpx;
}

.btn-primary {
  padding: 12rpx 30rpx;
  font-size: 24rpx;
  color: #fff;
  background: #e4393c;
  border-radius: 30rpx;
}

.empty-tip {
  text-align: center;
  padding: 80rpx 0;
  color: #999;
  font-size: 26rpx;
}
</style>
