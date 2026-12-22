<template>
  <view class="shop-detail-page">
    <!-- 商铺头部信息卡 -->
    <view
      v-if="shop"
      class="shop-banner"
    >
      <view class="banner-top">
        <view class="shop-title-wrap">
          <text class="tag">
            {{ shop.industryName || '自营商铺' }}
          </text>
          <text class="name">
            {{ shop.shopName }}
          </text>
        </view>
        <text
          v-if="shop.distanceText"
          class="dist"
        >
          {{ shop.distanceText }}
        </text>
      </view>
      <view class="intro">
        {{ shop.intro }}
      </view>
      <view class="meta">
        营业时间：{{ shop.openTime }} ｜ 满 ¥{{ shop.fullFreeShipping || 99 }} 包邮
      </view>
      <view class="meta">
        门店地址：{{ shop.shopAddress }}
      </view>

      <view class="banner-actions">
        <view
          class="act-btn"
          @tap="navigateToShop"
        >
          一键地图导航
        </view>
        <view
          class="act-btn secondary"
          @tap="openAiChat"
        >
          图文语音客服
        </view>
      </view>
    </view>

    <!-- 店内商品检索与排序 -->
    <view class="filter-bar">
      <view class="search-row">
        <input
          v-model="keyword"
          class="search-input"
          placeholder="搜索店内商品名称"
          confirm-type="search"
          @confirm="loadShopProducts"
        >
        <view
          class="search-go"
          @tap="loadShopProducts"
        >
          搜索
        </view>
      </view>
      <view class="sort-tabs">
        <view
          class="sort-tab"
          :class="{ active: sort === 0 }"
          @tap="changeSort(0)"
        >
          综合
        </view>
        <view
          class="sort-tab"
          :class="{ active: sort === 1 }"
          @tap="changeSort(1)"
        >
          销量 {{ sort === 1 ? (orderBy === 1 ? '↓' : '↑') : '' }}
        </view>
        <view
          class="sort-tab"
          :class="{ active: sort === 2 }"
          @tap="changeSort(2)"
        >
          价格 {{ sort === 2 ? (orderBy === 0 ? '↑' : '↓') : '' }}
        </view>
      </view>
    </view>

    <!-- 店内商品网格 -->
    <view class="prod-grid">
      <view
        v-for="prod in products"
        :key="prod.prodId"
        class="prod-card"
        @tap="toProdDetail(prod.prodId)"
      >
        <image
          class="prod-pic"
          :src="prod.pic"
          mode="aspectFill"
        />
        <view class="prod-info">
          <view class="prod-name">
            {{ prod.prodName }}
          </view>
          <view class="prod-bottom">
            <text class="prod-price">
              ¥{{ prod.price }}
            </text>
            <text class="prod-sold">
              已售 {{ prod.soldNum || 0 }}
            </text>
          </view>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
const shopId = ref(1)
const userLat = ref(null)
const userLng = ref(null)
const shop = ref(null)
const products = ref([])
const keyword = ref('')
const sort = ref(0)
const orderBy = ref(1)

onLoad((options) => {
  if (options.shopId) {
    shopId.value = Number(options.shopId)
  }
  if (options.lat && options.lng) {
    userLat.value = Number(options.lat)
    userLng.value = Number(options.lng)
  }
  loadShopDetail()
  loadShopProducts()
})

const loadShopDetail = () => {
  http.request({
    url: `/shop/detail/${shopId.value}`,
    method: 'GET',
    dontTrunLogin: true,
    data: userLat.value && userLng.value ? { lat: userLat.value, lng: userLng.value } : {}
  }).then(({ data }) => {
    shop.value = data.shop
    if (products.value.length === 0 && data.products) {
      products.value = data.products
    }
  })
}

const loadShopProducts = () => {
  http.request({
    url: '/shop/prods',
    method: 'GET',
    dontTrunLogin: true,
    data: {
      shopId: shopId.value,
      keyword: keyword.value,
      sort: sort.value,
      orderBy: orderBy.value,
      current: 1,
      size: 20
    }
  }).then(({ data }) => {
    products.value = data?.records || []
  })
}

const changeSort = (targetSort) => {
  if (sort.value === targetSort) {
    orderBy.value = orderBy.value === 1 ? 0 : 1
  } else {
    sort.value = targetSort
    orderBy.value = targetSort === 2 ? 0 : 1
  }
  loadShopProducts()
}

const toProdDetail = (prodId) => {
  uni.navigateTo({
    url: '/pages/prod/prod?prodid=' + prodId
  })
}

const navigateToShop = () => {
  if (!shop.value?.latitude || !shop.value?.longitude) {
    uni.showToast({ title: '门店暂无定位信息', icon: 'none' })
    return
  }
  const lat = Number(shop.value.latitude)
  const lng = Number(shop.value.longitude)
  // #ifdef H5
  window.open(`https://uri.amap.com/navigation?to=${lng},${lat},${encodeURIComponent(shop.value.shopName)}&mode=car&coordinate=gaode&callnative=1`, '_blank')
  // #endif
  // #ifndef H5
  uni.openLocation({
    latitude: lat,
    longitude: lng,
    name: shop.value.shopName,
    address: shop.value.shopAddress || '',
    scale: 16
  })
  // #endif
}

const openAiChat = () => {
  uni.navigateTo({
    url: '/pages/ai-chat/ai-chat'
  })
}
</script>

<style scoped lang="scss">
.shop-detail-page {
  min-height: 100vh;
  background: #f5f5f5;
  padding-bottom: 40rpx;
}

.shop-banner {
  background: linear-gradient(135deg, #e4393c, #c81623);
  color: #fff;
  padding: 28rpx 24rpx;
}

.banner-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12rpx;
}

.shop-title-wrap {
  display: flex;
  align-items: center;
  gap: 10rpx;
  flex-wrap: wrap;
}

.tag {
  background: rgba(255, 255, 255, 0.2);
  font-size: 20rpx;
  padding: 4rpx 12rpx;
  border-radius: 8rpx;
}

.name {
  font-size: 32rpx;
  font-weight: 700;
}

.dist {
  font-size: 22rpx;
  background: rgba(0, 0, 0, 0.2);
  padding: 6rpx 14rpx;
  border-radius: 20rpx;
}

.intro {
  font-size: 24rpx;
  opacity: 0.92;
  margin-bottom: 10rpx;
}

.meta {
  font-size: 22rpx;
  opacity: 0.85;
  margin-bottom: 6rpx;
}

.banner-actions {
  display: flex;
  gap: 16rpx;
  margin-top: 20rpx;
}

.act-btn {
  background: #fff;
  color: #e4393c;
  font-size: 24rpx;
  font-weight: 600;
  padding: 12rpx 26rpx;
  border-radius: 30rpx;
}

.act-btn.secondary {
  background: rgba(255, 255, 255, 0.18);
  color: #fff;
  border: 1px solid rgba(255, 255, 255, 0.65);
}

.filter-bar {
  background: #fff;
  padding: 16rpx 24rpx 0;
  margin-bottom: 16rpx;
}

.search-row {
  display: flex;
  align-items: center;
  background: #f5f5f5;
  border-radius: 34rpx;
  padding: 8rpx 12rpx 8rpx 24rpx;
}

.search-input {
  flex: 1;
  font-size: 26rpx;
}

.search-go {
  background: #e4393c;
  color: #fff;
  font-size: 24rpx;
  padding: 8rpx 24rpx;
  border-radius: 28rpx;
}

.sort-tabs {
  display: flex;
  justify-content: space-around;
  padding: 20rpx 0;
}

.sort-tab {
  font-size: 26rpx;
  color: #666;
}

.sort-tab.active {
  color: #e4393c;
  font-weight: 600;
}

.prod-grid {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  padding: 0 24rpx;
}

.prod-card {
  width: 48.5%;
  background: #fff;
  border-radius: 14rpx;
  overflow: hidden;
  margin-bottom: 20rpx;
  box-shadow: 0 4rpx 10rpx rgba(0, 0, 0, 0.04);
}

.prod-pic {
  width: 100%;
  height: 310rpx;
  background: #eee;
}

.prod-info {
  padding: 16rpx;
}

.prod-name {
  font-size: 26rpx;
  color: #222;
  line-height: 36rpx;
  height: 72rpx;
  overflow: hidden;
}

.prod-bottom {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  margin-top: 12rpx;
}

.prod-price {
  color: #e4393c;
  font-size: 30rpx;
  font-weight: 700;
}

.prod-sold {
  color: #999;
  font-size: 22rpx;
}
</style>
