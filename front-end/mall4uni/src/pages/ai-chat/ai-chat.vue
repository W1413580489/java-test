<template>
  <view class="ai-chat-page">
    <!-- 顶部多模态能力状态栏 -->
    <view class="status-bar">
      <view class="status-left">
        <text class="dot" />
        <text class="status-title">
          智能图文语音导购客服
        </text>
      </view>
      <text class="model-badge">
        {{ aiConfig.liveApiConfigured ? aiConfig.model : '图文语音引擎就绪' }}
      </text>
    </view>

    <!-- 快捷提问标签 -->
    <scroll-view
      scroll-x
      class="quick-scroll"
    >
      <view class="quick-list">
        <view
          v-for="(q, idx) in quickPrompts"
          :key="idx"
          class="quick-chip"
          @tap="sendQuickPrompt(q)"
        >
          {{ q }}
        </view>
      </view>
    </scroll-view>

    <!-- 消息对话流 -->
    <scroll-view
      scroll-y
      class="chat-body"
      :scroll-top="scrollTop"
    >
      <view
        v-for="(msg, idx) in messages"
        :key="idx"
        class="msg-row"
        :class="msg.role"
      >
        <view class="avatar">
          {{ msg.role === 'user' ? '我' : 'AI' }}
        </view>
        <view class="bubble-wrap">
          <view class="bubble">
            <!-- 图片预览 -->
            <image
              v-if="msg.imagePreview"
              :src="msg.imagePreview"
              mode="widthFix"
              class="msg-image"
            />
            <!-- 语音标识 -->
            <view
              v-if="msg.isVoice"
              class="voice-tag"
            >
              语音消息 {{ msg.voiceDuration ? msg.voiceDuration + 's' : '' }}
            </view>
            <!-- 文本内容 -->
            <text class="msg-text">
              {{ msg.content }}
            </text>

            <!-- 助手语音播报按钮 -->
            <view
              v-if="msg.role === 'assistant'"
              class="tts-btn"
              @tap="speakReply(msg)"
            >
              {{ msg.audioBase64 ? '播放AI原声回复' : '语音朗读回复' }}
            </view>
          </view>

          <!-- 关联商品图文推荐卡片 -->
          <view
            v-if="msg.products && msg.products.length"
            class="prod-recs"
          >
            <view
              v-for="prod in msg.products"
              :key="prod.prodId"
              class="rec-card"
              @tap="goProd(prod.prodId)"
            >
              <image
                class="rec-pic"
                :src="prod.pic"
                mode="aspectFill"
              />
              <view class="rec-info">
                <view class="rec-name">
                  {{ prod.prodName }}
                </view>
                <view class="rec-price">
                  ¥{{ prod.price }}
                </view>
              </view>
            </view>
          </view>
        </view>
      </view>

      <view
        v-if="sending"
        class="typing-tip"
      >
        AI 正在分析图文/语音并为您检索商城商品...
      </view>
    </scroll-view>

    <!-- 待发送图片预览条 -->
    <view
      v-if="pendingImagePreview"
      class="pending-media"
    >
      <image
        :src="pendingImagePreview"
        class="pending-thumb"
        mode="aspectFill"
      />
      <text class="pending-label">
        已选图片，输入问题或直接发送识物
      </text>
      <text
        class="pending-remove"
        @tap="clearPendingImage"
      >
        移除
      </text>
    </view>

    <!-- 底部图文语音输入栏 -->
    <view class="composer">
      <view
        class="icon-btn"
        @tap="toggleVoiceMode"
      >
        {{ voiceMode ? '键盘' : '语音' }}
      </view>
      <view
        class="icon-btn"
        @tap="chooseImage"
      >
        图片
      </view>

      <input
        v-if="!voiceMode"
        v-model="inputText"
        class="text-input"
        placeholder="输入商品/订单问题，或传图识物..."
        confirm-type="send"
        @confirm="sendMessage"
      >
      <view
        v-else
        class="voice-hold-btn"
        :class="{ recording: isRecording }"
        @tap="toggleRecording"
      >
        {{ isRecording ? '点击结束录音并发送...' : '点击开始语音提问' }}
      </view>

      <view
        class="send-btn"
        @tap="sendMessage"
      >
        发送
      </view>
    </view>
  </view>
</template>

<script setup>
const sessionId = ref('sess_' + Date.now())
const aiConfig = ref({
  model: 'qwen-omni-turbo',
  liveApiConfigured: false
})
const quickPrompts = ref([
  '推荐热销数码商品',
  '附近有哪些分布式门店？',
  '如何微信支付和生成快递单？',
  '支持拍照识物和语音问答吗？'
])

const messages = ref([
  {
    role: 'assistant',
    content: '您好！我是商城智能客服，支持【文字问答 + 拍照/相册图文识物 + 语音提问与语音播报】。请问有什么可以帮您？',
    products: []
  }
])
const inputText = ref('')
const sending = ref(false)
const scrollTop = ref(99999)

// 图片多模态状态
const pendingImagePreview = ref('')
const pendingImageBase64 = ref('')

// 语音交互状态
const voiceMode = ref(false)
const isRecording = ref(false)
let recordStartTime = 0
let mediaRecorder = null
let audioChunks = []
let speechRecognition = null
let recognizedTranscript = ''

onLoad(() => {
  http.request({
    url: '/ai/config',
    method: 'GET',
    dontTrunLogin: true
  }).then(({ data }) => {
    if (data) {
      aiConfig.value = data
    }
  }).catch(() => {})
})

const scrollToBottom = () => {
  nextTick(() => {
    scrollTop.value = scrollTop.value + 1000
  })
}

const sendQuickPrompt = (text) => {
  inputText.value = text
  sendMessage()
}

const clearPendingImage = () => {
  pendingImagePreview.value = ''
  pendingImageBase64.value = ''
}

/**
 * 选择图片（相册或拍照）并转为 Base64 发送给多模态 API
 */
const chooseImage = () => {
  uni.chooseImage({
    count: 1,
    sizeType: ['compressed'],
    sourceType: ['album', 'camera'],
    success: (res) => {
      const filePath = res.tempFilePaths[0]
      pendingImagePreview.value = filePath

      // #ifdef H5
      const file = res.tempFiles && res.tempFiles[0]
      if (file) {
        const reader = new FileReader()
        reader.onload = () => {
          pendingImageBase64.value = reader.result
        }
        reader.readAsDataURL(file)
      }
      // #endif

      // #ifndef H5
      const fs = uni.getFileSystemManager()
      fs.readFile({
        filePath,
        encoding: 'base64',
        success: (r) => {
          pendingImageBase64.value = 'data:image/jpeg;base64,' + r.data
        }
      })
      // #endif
    }
  })
}

const toggleVoiceMode = () => {
  voiceMode.value = !voiceMode.value
}

/**
 * 语音录制与识别（H5 使用 MediaRecorder + Web Speech API；小程序/App 使用 uni.getRecorderManager）
 */
const toggleRecording = () => {
  if (!isRecording.value) {
    startRecording()
  } else {
    stopRecording()
  }
}

const startRecording = () => {
  isRecording.value = true
  recordStartTime = Date.now()
  recognizedTranscript = ''

  // #ifdef H5
  const SpeechRec = window.SpeechRecognition || window.webkitSpeechRecognition
  if (SpeechRec) {
    speechRecognition = new SpeechRec()
    speechRecognition.lang = 'zh-CN'
    speechRecognition.continuous = true
    speechRecognition.interimResults = false
    speechRecognition.onresult = (event) => {
      for (let i = event.resultIndex; i < event.results.length; i++) {
        recognizedTranscript += event.results[i][0].transcript
      }
    }
    try {
      speechRecognition.start()
    } catch (e) {}
  }

  if (navigator.mediaDevices && navigator.mediaDevices.getUserMedia) {
    navigator.mediaDevices.getUserMedia({ audio: true }).then((stream) => {
      audioChunks = []
      mediaRecorder = new MediaRecorder(stream)
      mediaRecorder.ondataavailable = (e) => {
        if (e.data.size > 0) audioChunks.push(e.data)
      }
      mediaRecorder.onstop = () => {
        stream.getTracks().forEach(t => t.stop())
        const blob = new Blob(audioChunks, { type: 'audio/webm' })
        const reader = new FileReader()
        reader.onloadend = () => {
          const duration = Math.max(1, Math.round((Date.now() - recordStartTime) / 1000))
          sendVoicePayload(reader.result, 'webm', recognizedTranscript, duration)
        }
        reader.readAsDataURL(blob)
      }
      mediaRecorder.start()
    }).catch(() => {
      isRecording.value = false
      uni.showToast({ title: '无法访问麦克风，请检查浏览器权限', icon: 'none' })
    })
  } else {
    isRecording.value = false
    uni.showToast({ title: '当前环境不支持录音，请使用文字输入', icon: 'none' })
  }
  // #endif

  // #ifndef H5
  const recorderManager = uni.getRecorderManager()
  recorderManager.onStop((res) => {
    const duration = Math.max(1, Math.round((res.duration || 1000) / 1000))
    const fs = uni.getFileSystemManager()
    fs.readFile({
      filePath: res.tempFilePath,
      encoding: 'base64',
      success: (r) => {
        sendVoicePayload(r.data, 'mp3', '', duration)
      }
    })
  })
  recorderManager.start({ format: 'mp3' })
  // #endif
}

const stopRecording = () => {
  isRecording.value = false
  // #ifdef H5
  if (speechRecognition) {
    try { speechRecognition.stop() } catch (e) {}
  }
  if (mediaRecorder && mediaRecorder.state !== 'inactive') {
    mediaRecorder.stop()
  }
  // #endif

  // #ifndef H5
  uni.getRecorderManager().stop()
  // #endif
}

const sendVoicePayload = (audioBase64, audioFormat, transcript, duration) => {
  messages.value.push({
    role: 'user',
    isVoice: true,
    voiceDuration: duration,
    content: transcript || '（发送了一段语音提问）'
  })
  scrollToBottom()

  callAiApi({
    sessionId: sessionId.value,
    msgType: 'voice',
    message: transcript,
    voiceText: transcript,
    audioBase64,
    audioFormat,
    enableVoiceReply: true
  })
}

const sendMessage = () => {
  const text = inputText.value.trim()
  const imgPreview = pendingImagePreview.value
  const imgBase64 = pendingImageBase64.value

  if (!text && !imgBase64) {
    return
  }

  messages.value.push({
    role: 'user',
    content: text || '请帮我识别这张图片并推荐商城同款商品',
    imagePreview: imgPreview
  })
  inputText.value = ''
  clearPendingImage()
  scrollToBottom()

  callAiApi({
    sessionId: sessionId.value,
    msgType: imgBase64 ? 'image' : 'text',
    message: text,
    imageBase64: imgBase64,
    enableVoiceReply: false
  })
}

const callAiApi = (payload) => {
  sending.value = true
  http.request({
    url: '/ai/chat',
    method: 'POST',
    dontTrunLogin: true,
    data: payload
  }).then(({ data }) => {
    if (data?.sessionId) {
      sessionId.value = data.sessionId
    }
    messages.value.push({
      role: 'assistant',
      content: data?.reply || '抱歉，我暂时没有理解您的问题。',
      audioBase64: data?.audioBase64 || '',
      products: data?.products || []
    })
    scrollToBottom()
  }).catch(() => {
    messages.value.push({
      role: 'assistant',
      content: '网络开小差了，请稍后再试。',
      products: []
    })
  }).finally(() => {
    sending.value = false
    scrollToBottom()
  })
}

/**
 * 播报 AI 语音回复：优先播放后端多模态 API 返回的音频流，否则调用浏览器 TTS 朗读
 */
const speakReply = (msg) => {
  // #ifdef H5
  if (msg.audioBase64) {
    const audio = new Audio('data:audio/wav;base64,' + msg.audioBase64)
    audio.play()
    return
  }
  if (window.speechSynthesis) {
    window.speechSynthesis.cancel()
    const utter = new SpeechSynthesisUtterance(msg.content)
    utter.lang = 'zh-CN'
    window.speechSynthesis.speak(utter)
  } else {
    uni.showToast({ title: '当前浏览器不支持语音播报', icon: 'none' })
  }
  // #endif
  // #ifndef H5
  uni.showToast({ title: '已在终端触发语音播报', icon: 'none' })
  // #endif
}

const goProd = (prodId) => {
  uni.navigateTo({
    url: '/pages/prod/prod?prodid=' + prodId
  })
}
</script>

<style scoped lang="scss">
.ai-chat-page {
  display: flex;
  flex-direction: column;
  height: 100vh;
  background: #f4f5f7;
}

.status-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 18rpx 24rpx;
  background: #e4393c;
  color: #fff;
}

.status-left {
  display: flex;
  align-items: center;
  gap: 10rpx;
}

.dot {
  width: 14rpx;
  height: 14rpx;
  border-radius: 50%;
  background: #52c41a;
}

.status-title {
  font-size: 28rpx;
  font-weight: 600;
}

.model-badge {
  font-size: 20rpx;
  background: rgba(255, 255, 255, 0.2);
  padding: 6rpx 14rpx;
  border-radius: 20rpx;
}

.quick-scroll {
  background: #fff;
  white-space: nowrap;
  border-bottom: 1px solid #eee;
}

.quick-list {
  display: inline-flex;
  padding: 14rpx 20rpx;
  gap: 14rpx;
}

.quick-chip {
  font-size: 22rpx;
  color: #e4393c;
  background: #fff1f0;
  border: 1px solid #ffccc7;
  padding: 8rpx 20rpx;
  border-radius: 26rpx;
}

.chat-body {
  flex: 1;
  padding: 24rpx;
  box-sizing: border-box;
  overflow-y: auto;
}

.msg-row {
  display: flex;
  align-items: flex-start;
  margin-bottom: 24rpx;
  gap: 16rpx;
}

.msg-row.user {
  flex-direction: row-reverse;
}

.avatar {
  width: 68rpx;
  height: 68rpx;
  border-radius: 50%;
  background: #e4393c;
  color: #fff;
  font-size: 24rpx;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.msg-row.user .avatar {
  background: #333;
}

.bubble-wrap {
  max-width: 76%;
}

.bubble {
  background: #fff;
  padding: 20rpx 24rpx;
  border-radius: 16rpx;
  box-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.04);
}

.msg-row.user .bubble {
  background: #e4393c;
  color: #fff;
}

.msg-image {
  width: 300rpx;
  border-radius: 12rpx;
  margin-bottom: 12rpx;
  display: block;
}

.voice-tag {
  font-size: 22rpx;
  background: rgba(255, 255, 255, 0.22);
  padding: 6rpx 14rpx;
  border-radius: 10rpx;
  margin-bottom: 8rpx;
  display: inline-block;
}

.msg-text {
  font-size: 26rpx;
  line-height: 40rpx;
  white-space: pre-wrap;
}

.tts-btn {
  margin-top: 14rpx;
  font-size: 22rpx;
  color: #e4393c;
  display: inline-block;
  padding: 6rpx 16rpx;
  background: #fff1f0;
  border-radius: 20rpx;
}

.prod-recs {
  margin-top: 14rpx;
  display: flex;
  flex-direction: column;
  gap: 12rpx;
}

.rec-card {
  display: flex;
  background: #fff;
  border-radius: 12rpx;
  padding: 14rpx;
  gap: 14rpx;
  box-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.05);
}

.rec-pic {
  width: 100rpx;
  height: 100rpx;
  border-radius: 8rpx;
  flex-shrink: 0;
}

.rec-info {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.rec-name {
  font-size: 24rpx;
  color: #222;
}

.rec-price {
  font-size: 26rpx;
  color: #e4393c;
  font-weight: 700;
}

.typing-tip {
  text-align: center;
  font-size: 22rpx;
  color: #999;
  padding: 12rpx 0;
}

.pending-media {
  display: flex;
  align-items: center;
  gap: 16rpx;
  padding: 12rpx 24rpx;
  background: #fff;
  border-top: 1px solid #eee;
}

.pending-thumb {
  width: 72rpx;
  height: 72rpx;
  border-radius: 8rpx;
}

.pending-label {
  flex: 1;
  font-size: 22rpx;
  color: #666;
}

.pending-remove {
  font-size: 22rpx;
  color: #e4393c;
}

.composer {
  display: flex;
  align-items: center;
  gap: 12rpx;
  padding: 16rpx 20rpx;
  background: #fff;
  border-top: 1px solid #e8e8e8;
}

.icon-btn {
  padding: 12rpx 18rpx;
  font-size: 24rpx;
  color: #333;
  background: #f2f3f5;
  border-radius: 12rpx;
}

.text-input {
  flex: 1;
  background: #f5f5f5;
  border-radius: 32rpx;
  padding: 14rpx 22rpx;
  font-size: 26rpx;
}

.voice-hold-btn {
  flex: 1;
  text-align: center;
  background: #f5f5f5;
  color: #333;
  border-radius: 32rpx;
  padding: 16rpx 20rpx;
  font-size: 26rpx;
  font-weight: 600;
}

.voice-hold-btn.recording {
  background: #fdebec;
  color: #e4393c;
}

.send-btn {
  background: #e4393c;
  color: #fff;
  font-size: 26rpx;
  padding: 14rpx 28rpx;
  border-radius: 32rpx;
}
</style>
