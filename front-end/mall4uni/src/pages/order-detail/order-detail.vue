<template>
  <view class="container">
    <view class="order-detail">
      <view
        v-if="userAddrDto"
        class="delivery-addr"
      >
        <view class="user-info">
          <text class="item">
            {{ userAddrDto.receiver }}
          </text>
          <text class="item">
            {{ userAddrDto.mobile }}
          </text>
        </view>
        <view class="addr">
          {{ userAddrDto.province }}{{ userAddrDto.city }}{{ userAddrDto.area }}{{
            userAddrDto.area
          }}{{ userAddrDto.addr }}
        </view>
      </view>

      <!-- 商品信息 -->
      <view
        v-if="orderItemDtos"
        class="prod-item"
      >
        <block
          v-for="(item, index) in orderItemDtos"
          :key="index"
        >
          <view
            class="item-cont"
            :data-prodid="item.prodId"
            @tap="toProdPage"
          >
            <view class="prod-pic">
              <image :src="item.pic" />
            </view>
            <view class="prod-info">
              <view class="prodname">
                {{ item.prodName }}
              </view>
              <view class="prod-info-cont">
                <text class="number">
                  数量：{{ item.prodCount }}
                </text>
                <text class="info-item">
                  {{ item.skuName }}
                </text>
              </view>
              <view class="price-nums clearfix">
                <text class="prodprice">
                  <text class="symbol">
                    ￥
                  </text>
                  <text class="big-num">
                    {{ wxs.parsePrice(item.price)[0] }}
                  </text>
                  <text class="small-num">
                    .{{ wxs.parsePrice(item.price)[1] }}
                  </text>
                </text>
                <view class="btn-box" />
              </view>
            </view>
          </view>
        </block>
      </view>

      <!-- 订单信息 -->
      <view class="order-msg">
        <view class="msg-item">
          <view class="item">
            <text class="item-tit">
              订单编号：
            </text>
            <text class="item-txt">
              {{ orderNumber }}
            </text>
          </view>
          <view class="item">
            <text class="item-tit">
              下单时间：
            </text>
            <text class="item-txt">
              {{ createTime }}
            </text>
          </view>
        </view>
        <view class="msg-item">
          <view class="item">
            <text class="item-tit">
              支付方式：
            </text>
            <text class="item-txt">
              微信支付
            </text>
          </view>
          <view class="item">
            <text class="item-tit">
              配送方式：
            </text>
            <text class="item-txt">
              普通配送
            </text>
          </view>
          <view class="item">
            <text
              v-if="!!remarks"
              class="item-tit"
            >
              订单备注：
            </text>
            <text class="item-txt remarks">
              {{ remarks }}
            </text>
          </view>
        </view>
      </view>

      <view class="order-msg">
        <view class="msg-item">
          <view class="item">
            <view class="item-tit">
              订单总额：
            </view>
            <view class="item-txt price">
              <text class="symbol">
                ￥
              </text>
              <text class="big-num">
                {{ wxs.parsePrice(total)[0] }}
              </text>
              <text class="small-num">
                .{{ wxs.parsePrice(total)[1] }}
              </text>
            </view>
          </view>
          <view class="item">
            <view class="item-tit">
              运费：
            </view>
            <view class="item-txt price">
              <text class="symbol">
                ￥
              </text>
              <text class="big-num">
                {{ wxs.parsePrice(transfee)[0] }}
              </text>
              <text class="small-num">
                .{{ wxs.parsePrice(transfee)[1] }}
              </text>
            </view>
          </view>
          <view class="item">
            <view class="item-tit">
              优惠券：
            </view>
            <view class="item-txt price">
              <text class="symbol">
                -￥
              </text>
              <text class="big-num">
                {{ wxs.parsePrice(reduceAmount)[0] }}
              </text>
              <text class="small-num">
                .{{ wxs.parsePrice(reduceAmount)[1] }}
              </text>
            </view>
          </view>
          <view class="item payment">
            <view class="item-txt price">
              实付款：
              <text class="symbol">
                ￥
              </text>
              <text class="big-num">
                {{ wxs.parsePrice(actualTotal)[0] }}
              </text>
              <text class="small-num">
                .{{ wxs.parsePrice(actualTotal)[1] }}
              </text>
            </view>
          </view>
        </view>
      </view>

      <!-- 微信付款与电子面单派发快递公司操作区 -->
      <view
        style="background:#fff;margin:20rpx 0;padding:24rpx;border-radius:12rpx;"
      >
        <view style="font-size:28rpx;font-weight:700;color:#222;margin-bottom:16rpx;">
          微信支付与快递派单服务
        </view>

        <!-- 待付款状态：微信付款 -->
        <view
          v-if="status === 1"
          style="margin-bottom:16rpx;"
        >
          <view
            style="background:#07c160;color:#fff;text-align:center;padding:20rpx;border-radius:12rpx;font-size:28rpx;font-weight:600;"
            @tap="handleWxPay"
          >
            微信支付（立即付款 ￥{{ actualTotal }}）
          </view>
        </view>

        <!-- 已付款待发货：选择快递公司并生成电子面单发给快递公司 -->
        <view
          v-if="status === 2 && !waybillInfo"
          style="display:flex;flex-direction:column;gap:16rpx;"
        >
          <picker
            :range="expressCompanies"
            range-key="dvyName"
            :value="selectedCompanyIndex"
            @change="onCompanyChange"
          >
            <view style="padding:18rpx 20rpx;background:#f5f5f5;border-radius:10rpx;font-size:26rpx;color:#333;">
              选择快递公司：{{ expressCompanies[selectedCompanyIndex]?.dvyName || '京东物流' }}（点击切换）
            </view>
          </picker>
          <view
            style="background:#e4393c;color:#fff;text-align:center;padding:20rpx;border-radius:12rpx;font-size:28rpx;font-weight:600;"
            @tap="handleGenerateWaybill"
          >
            生成电子面单并发给快递公司
          </view>
        </view>

        <!-- 已生成电子面单：展示面单号、派单回执并跳转物流轨迹 -->
        <view
          v-if="waybillInfo"
          style="background:#fff7f7;border:1px solid #f5dada;padding:20rpx;border-radius:10rpx;font-size:24rpx;color:#444;line-height:40rpx;"
        >
          <view style="font-weight:700;color:#e4393c;margin-bottom:6rpx;">
            已生成电子面单并派发给 {{ waybillInfo.dvyName }}
          </view>
          <view>快递单号：{{ waybillInfo.waybillNo }}</view>
          <view>派单模式：{{ waybillInfo.dispatchMode }}</view>
          <view>寄件门店：{{ waybillInfo.senderName }}</view>
          <view
            style="margin-top:16rpx;background:#e4393c;color:#fff;text-align:center;padding:14rpx;border-radius:8rpx;font-size:26rpx;"
            @tap="toExpressDelivery"
          >
            查看实时物流轨迹
          </view>
        </view>
      </view>

      <!-- 底部栏 -->
      <view
        v-if="status==5||status==6"
        class="order-detail-footer"
      >
        <text
          v-if="status==5||status==6"
          class="dele-order"
          @tap="delOrderList"
        >
          删除订单
        </text>
      </view>
    </view>
  </view>
</template>

<script setup>
const wxs = number()

/**
 * 生命周期函数--监听页面加载
 */
onLoad((options) => {
  loadOrderDetail(options.orderNum)
  loadExpressCompanies()
})

/**
 * 跳转商品详情页
 * @param e
 */
const toProdPage = (e) => {
  const prodid = e.currentTarget.dataset.prodid
  uni.navigateTo({
    url: '/pages/prod/prod?prodid=' + prodid
  })
}

const remarks = ref('')
const orderItemDtos = ref([])
const reduceAmount = ref('')
const transfee = ref('')
const status = ref(0)
const actualTotal = ref(0)
const userAddrDto = ref(null)
const orderNumber = ref('')
const createTime = ref('')
const total = ref(0) // 商品总额

// 快递公司与电子面单状态
const expressCompanies = ref([{ dvyId: 30, dvyName: '京东物流' }])
const selectedCompanyIndex = ref(0)
const waybillInfo = ref(null)

const loadExpressCompanies = () => {
  http.request({
    url: '/express/companies',
    method: 'GET',
    dontTrunLogin: true
  }).then(({ data }) => {
    if (Array.isArray(data) && data.length > 0) {
      expressCompanies.value = data
      const jdIdx = data.findIndex(item => item.dvyName && item.dvyName.includes('京东'))
      selectedCompanyIndex.value = jdIdx >= 0 ? jdIdx : 0
    }
  }).catch(() => {})
}

const onCompanyChange = (e) => {
  selectedCompanyIndex.value = Number(e.detail.value)
}

const loadWaybill = (orderNum) => {
  http.request({
    url: '/p/express/waybill',
    method: 'GET',
    data: { orderNumber: orderNum }
  }).then(({ data }) => {
    waybillInfo.value = data || null
  }).catch(() => {})
}

/**
 * 微信一键支付
 */
const handleWxPay = () => {
  uni.showLoading({ title: '微信支付中...' })
  http.request({
    url: '/p/order/wxPay',
    method: 'POST',
    data: {
      orderNumbers: orderNumber.value,
      payType: 1
    }
  }).then(({ data }) => {
    uni.hideLoading()
    uni.showToast({
      title: data?.message || '微信支付成功',
      icon: 'success'
    })
    loadOrderDetail(orderNumber.value)
  }).catch(() => {
    uni.hideLoading()
  })
}

/**
 * 生成电子面单并发送给快递公司
 */
const handleGenerateWaybill = () => {
  const company = expressCompanies.value[selectedCompanyIndex.value]
  uni.showLoading({ title: '正在派单给快递公司...' })
  http.request({
    url: '/p/express/generateAndDispatch',
    method: 'POST',
    data: {
      orderNumber: orderNumber.value,
      dvyId: company ? company.dvyId : 30
    }
  }).then(({ data }) => {
    uni.hideLoading()
    waybillInfo.value = data
    uni.showToast({
      title: `面单 ${data.waybillNo} 已发送至${data.dvyName}`,
      icon: 'none'
    })
    loadOrderDetail(orderNumber.value)
  }).catch(() => {
    uni.hideLoading()
  })
}

const toExpressDelivery = () => {
  uni.navigateTo({
    url: '/pages/express-delivery/express-delivery?orderNumber=' + orderNumber.value
  })
}

/**
 * 加载订单数据
 */
const loadOrderDetail = (orderNum) => {
  uni.showLoading() // 加载订单详情
  http.request({
    url: '/p/myOrder/orderDetail',
    method: 'GET',
    data: {
      orderNumber: orderNum
    }
  })
    .then(({ data }) => {
      orderNumber.value = orderNum
      actualTotal.value = data.actualTotal
      userAddrDto.value = data.userAddrDto
      remarks.value = data.remarks
      orderItemDtos.value = data.orderItemDtos
      createTime.value = data.createTime
      status.value = data.status
      transfee.value = data.transfee
      reduceAmount.value = data.reduceAmount
      total.value = data.total
      uni.hideLoading()
      loadWaybill(orderNum)
    })
}

/**
 * 删除已完成||已取消的订单
 */
const delOrderList = () => {
  uni.showModal({
    title: '',
    content: '确定要删除此订单吗？',
    confirmColor: '#eb2444',
    success (res) {
      if (res.confirm) {
        uni.showLoading()
        http.request({
          url: '/p/myOrder/' + orderNumber.value,
          method: 'DELETE'
        })
          .then(() => {
            uni.hideLoading()
            uni.showToast({
              title: res || '删除成功',
              icon: 'none'
            })
            setTimeout(() => {
              uni.redirectTo({
                url: '/pages/orderList/orderList'
              })
            }, 1000)
          })
      }
    }
  })
}
</script>

<style scoped lang="scss">
@use './order-detail.scss';
</style>
