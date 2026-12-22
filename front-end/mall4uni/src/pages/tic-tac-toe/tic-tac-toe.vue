<template>
  <view class="ttt-page">
    <!-- 顶部标题与连接模式标识 -->
    <view class="header-card">
      <view class="title-row">
        <text class="title">
          井字棋小游戏
        </text>
        <text class="mode-badge">
          {{ backendConnected ? 'Java 后端联机引擎' : '本地离线引擎' }}
        </text>
      </view>
      <text class="subtitle">
        Spring Boot + Uni-APP · 支持人机 Minimax 算法与双人同屏对战
      </text>
    </view>

    <!-- 对战模式与难度控制 -->
    <view class="control-card">
      <view class="seg-row">
        <view
          class="seg-btn"
          :class="{ active: mode === 'PVE' }"
          @tap="switchMode('PVE')"
        >
          人机对战 (PVE)
        </view>
        <view
          class="seg-btn"
          :class="{ active: mode === 'PVP' }"
          @tap="switchMode('PVP')"
        >
          双人对战 (PVP)
        </view>
      </view>

      <view
        v-if="mode === 'PVE'"
        class="sub-options"
      >
        <view class="opt-group">
          <text class="opt-label">
            AI难度：
          </text>
          <text
            class="opt-chip"
            :class="{ active: difficulty === 'EASY' }"
            @tap="switchDifficulty('EASY')"
          >
            简单
          </text>
          <text
            class="opt-chip"
            :class="{ active: difficulty === 'HARD' }"
            @tap="switchDifficulty('HARD')"
          >
            困难(Minimax)
          </text>
        </view>
        <view class="opt-group">
          <text class="opt-label">
            执子：
          </text>
          <text
            class="opt-chip"
            :class="{ active: playerSymbol === 'X' }"
            @tap="switchSymbol('X')"
          >
            先手 X
          </text>
          <text
            class="opt-chip"
            :class="{ active: playerSymbol === 'O' }"
            @tap="switchSymbol('O')"
          >
            后手 O
          </text>
        </view>
      </view>
    </view>

    <!-- 战绩计分板 -->
    <view class="score-bar">
      <view class="score-item x-box">
        <text class="score-label">
          X 胜
        </text>
        <text class="score-val">
          {{ scoreboard.xWins }}
        </text>
      </view>
      <view class="score-item draw-box">
        <text class="score-label">
          平局
        </text>
        <text class="score-val">
          {{ scoreboard.draws }}
        </text>
      </view>
      <view class="score-item o-box">
        <text class="score-label">
          O 胜
        </text>
        <text class="score-val">
          {{ scoreboard.oWins }}
        </text>
      </view>
    </view>

    <!-- 当前回合 / 胜负状态提示 -->
    <view
      class="status-banner"
      :class="statusClass"
    >
      {{ statusText }}
    </view>

    <!-- 3x3 井字棋棋盘 -->
    <view class="board-wrap">
      <view class="board">
        <view
          v-for="(cell, idx) in board"
          :key="idx"
          class="cell"
          :class="{
            'cell-x': cell === 'X',
            'cell-o': cell === 'O',
            'cell-win': winLine.includes(idx)
          }"
          @tap="handleCellTap(idx)"
        >
          <text class="cell-symbol">
            {{ cell }}
          </text>
        </view>
      </view>
    </view>

    <!-- 底部操作按钮 -->
    <view class="action-bar">
      <view
        class="btn-outline"
        @tap="handleUndo"
      >
        悔棋一步
      </view>
      <view
        class="btn-primary"
        @tap="startNewGame"
      >
        重新开局
      </view>
    </view>
  </view>
</template>

<script setup>
const WIN_LINES = [
  [0, 1, 2], [3, 4, 5], [6, 7, 8],
  [0, 3, 6], [1, 4, 7], [2, 5, 8],
  [0, 4, 8], [2, 4, 6]
]

const gameId = ref('')
const backendConnected = ref(true)
const mode = ref('PVE')
const difficulty = ref('HARD')
const playerSymbol = ref('X')
const board = ref(['', '', '', '', '', '', '', '', ''])
const currentTurn = ref('X')
const status = ref('PLAYING')
const winLine = ref([])
const history = ref([])
const scoreboard = ref({ xWins: 0, oWins: 0, draws: 0 })
const busy = ref(false)

const statusText = computed(() => {
  if (status.value === 'X_WIN') return '🎉 X 方获胜！'
  if (status.value === 'O_WIN') return '🎉 O 方获胜！'
  if (status.value === 'DRAW') return '🤝 棋逢对手，本局平局！'
  if (mode.value === 'PVE') {
    return currentTurn.value === playerSymbol.value
      ? `轮到你落子（执 ${playerSymbol.value}）`
      : 'AI 正在思考...'
  }
  return `当前回合：${currentTurn.value} 方落子`
})

const statusClass = computed(() => {
  if (status.value === 'X_WIN') return 'win-x'
  if (status.value === 'O_WIN') return 'win-o'
  if (status.value === 'DRAW') return 'draw'
  return ''
})

onLoad(() => {
  startNewGame()
})

const applyServerState = (data) => {
  gameId.value = data.gameId
  board.value = data.board || ['', '', '', '', '', '', '', '', '']
  currentTurn.value = data.currentTurn || 'X'
  status.value = data.status || 'PLAYING'
  winLine.value = data.winLine || []
  if (data.scoreboard) {
    scoreboard.value = data.scoreboard
  }
}

const startNewGame = () => {
  busy.value = true
  http.request({
    url: '/game/tictactoe/new',
    method: 'POST',
    dontTrunLogin: true,
    hasCatch: true,
    data: {
      mode: mode.value,
      difficulty: difficulty.value,
      playerSymbol: playerSymbol.value
    }
  }).then(({ data }) => {
    backendConnected.value = true
    applyServerState(data)
  }).catch(() => {
    // 后端未启动时自动切到本地离线引擎，保证页面随时可玩
    backendConnected.value = false
    resetLocalGame()
  }).finally(() => {
    busy.value = false
  })
}

const handleCellTap = (idx) => {
  if (busy.value || status.value !== 'PLAYING' || board.value[idx]) {
    return
  }
  if (backendConnected.value && gameId.value) {
    busy.value = true
    http.request({
      url: '/game/tictactoe/move',
      method: 'POST',
      dontTrunLogin: true,
      hasCatch: true,
      data: {
        gameId: gameId.value,
        index: idx
      }
    }).then(({ data }) => {
      applyServerState(data)
    }).catch(() => {
      backendConnected.value = false
      makeLocalMove(idx)
    }).finally(() => {
      busy.value = false
    })
  } else {
    makeLocalMove(idx)
  }
}

const handleUndo = () => {
  if (busy.value || status.value !== 'PLAYING') {
    return
  }
  if (backendConnected.value && gameId.value) {
    busy.value = true
    http.request({
      url: '/game/tictactoe/undo',
      method: 'POST',
      dontTrunLogin: true,
      hasCatch: true,
      data: { gameId: gameId.value }
    }).then(({ data }) => {
      applyServerState(data)
    }).finally(() => {
      busy.value = false
    })
  } else {
    undoLocal()
  }
}

const switchMode = (m) => {
  if (mode.value === m) return
  mode.value = m
  startNewGame()
}

const switchDifficulty = (d) => {
  if (difficulty.value === d) return
  difficulty.value = d
  startNewGame()
}

const switchSymbol = (s) => {
  if (playerSymbol.value === s) return
  playerSymbol.value = s
  startNewGame()
}

// ==================== 本地离线兜底引擎（与 Java 后端同算法） ====================
const resetLocalGame = () => {
  board.value = ['', '', '', '', '', '', '', '', '']
  currentTurn.value = 'X'
  status.value = 'PLAYING'
  winLine.value = []
  history.value = []
  if (mode.value === 'PVE' && playerSymbol.value === 'O') {
    const aiIdx = computeLocalAiMove(board.value, 'X', 'O')
    if (aiIdx >= 0) {
      board.value[aiIdx] = 'X'
      history.value.push(aiIdx)
      currentTurn.value = 'O'
    }
  }
}

const makeLocalMove = (idx) => {
  const b = [...board.value]
  b[idx] = currentTurn.value
  board.value = b
  history.value.push(idx)
  if (evaluateLocal()) return

  const next = currentTurn.value === 'X' ? 'O' : 'X'
  currentTurn.value = next
  const aiSym = playerSymbol.value === 'X' ? 'O' : 'X'
  if (mode.value === 'PVE' && next === aiSym) {
    const aiIdx = computeLocalAiMove(board.value, aiSym, playerSymbol.value)
    if (aiIdx >= 0) {
      const b2 = [...board.value]
      b2[aiIdx] = aiSym
      board.value = b2
      history.value.push(aiIdx)
      if (!evaluateLocal()) {
        currentTurn.value = playerSymbol.value
      }
    }
  }
}

const undoLocal = () => {
  if (history.value.length === 0) return
  const steps = mode.value === 'PVE' && history.value.length >= 2 ? 2 : 1
  const b = [...board.value]
  for (let i = 0; i < steps && history.value.length > 0; i++) {
    const last = history.value.pop()
    const sym = b[last]
    b[last] = ''
    currentTurn.value = sym
  }
  board.value = b
  winLine.value = []
}

const evaluateLocal = () => {
  const b = board.value
  for (const line of WIN_LINES) {
    if (b[line[0]] && b[line[0]] === b[line[1]] && b[line[1]] === b[line[2]]) {
      winLine.value = line
      if (b[line[0]] === 'X') {
        status.value = 'X_WIN'
        scoreboard.value.xWins++
      } else {
        status.value = 'O_WIN'
        scoreboard.value.oWins++
      }
      return true
    }
  }
  if (b.every(c => c !== '')) {
    status.value = 'DRAW'
    scoreboard.value.draws++
    return true
  }
  return false
}

const computeLocalAiMove = (b, ai, human) => {
  const empty = []
  for (let i = 0; i < 9; i++) {
    if (!b[i]) empty.push(i)
  }
  if (empty.length === 0) return -1
  if (difficulty.value === 'EASY' && Math.random() < 0.5) {
    return empty[Math.floor(Math.random() * empty.length)]
  }
  if (empty.length === 9) return 4
  const copy = [...b]
  let bestScore = -999
  let bestMove = empty[0]
  for (const idx of empty) {
    copy[idx] = ai
    const score = minimaxLocal(copy, 0, false, ai, human)
    copy[idx] = ''
    if (score > bestScore) {
      bestScore = score
      bestMove = idx
    }
  }
  return bestMove
}

const minimaxLocal = (b, depth, isMax, ai, human) => {
  for (const [a, c, d] of WIN_LINES) {
    if (b[a] && b[a] === b[c] && b[c] === b[d]) {
      return b[a] === ai ? 10 - depth : depth - 10
    }
  }
  if (b.every(v => v !== '')) return 0
  if (isMax) {
    let best = -999
    for (let i = 0; i < 9; i++) {
      if (!b[i]) {
        b[i] = ai
        best = Math.max(best, minimaxLocal(b, depth + 1, false, ai, human))
        b[i] = ''
      }
    }
    return best
  } else {
    let best = 999
    for (let i = 0; i < 9; i++) {
      if (!b[i]) {
        b[i] = human
        best = Math.min(best, minimaxLocal(b, depth + 1, true, ai, human))
        b[i] = ''
      }
    }
    return best
  }
}
</script>

<style scoped lang="scss">
.ttt-page {
  min-height: 100vh;
  background: #f5f5f7;
  padding: 24rpx;
  box-sizing: border-box;
}

.header-card {
  background: linear-gradient(135deg, #e4393c, #c81623);
  color: #fff;
  border-radius: 20rpx;
  padding: 28rpx 26rpx;
  margin-bottom: 20rpx;
}

.title-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10rpx;
}

.title {
  font-size: 36rpx;
  font-weight: 700;
}

.mode-badge {
  font-size: 20rpx;
  background: rgba(255, 255, 255, 0.22);
  padding: 6rpx 16rpx;
  border-radius: 24rpx;
}

.subtitle {
  font-size: 22rpx;
  opacity: 0.9;
}

.control-card {
  background: #fff;
  border-radius: 18rpx;
  padding: 20rpx;
  margin-bottom: 20rpx;
  box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.04);
}

.seg-row {
  display: flex;
  background: #f2f3f5;
  border-radius: 14rpx;
  padding: 6rpx;
  gap: 8rpx;
}

.seg-btn {
  flex: 1;
  text-align: center;
  padding: 16rpx 0;
  font-size: 26rpx;
  color: #555;
  border-radius: 10rpx;
  font-weight: 600;
}

.seg-btn.active {
  background: #e4393c;
  color: #fff;
}

.sub-options {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 14rpx;
  margin-top: 18rpx;
  padding-top: 16rpx;
  border-top: 1px solid #f0f0f0;
}

.opt-group {
  display: flex;
  align-items: center;
  gap: 10rpx;
}

.opt-label {
  font-size: 24rpx;
  color: #666;
}

.opt-chip {
  font-size: 22rpx;
  padding: 8rpx 18rpx;
  border-radius: 24rpx;
  background: #f2f3f5;
  color: #555;
}

.opt-chip.active {
  background: #fdebec;
  color: #e4393c;
  font-weight: 600;
}

.score-bar {
  display: flex;
  gap: 16rpx;
  margin-bottom: 20rpx;
}

.score-item {
  flex: 1;
  background: #fff;
  border-radius: 16rpx;
  padding: 18rpx 12rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  box-shadow: 0 4rpx 10rpx rgba(0, 0, 0, 0.03);
}

.score-label {
  font-size: 22rpx;
  color: #777;
  margin-bottom: 6rpx;
}

.score-val {
  font-size: 36rpx;
  font-weight: 700;
}

.x-box .score-val {
  color: #e4393c;
}

.o-box .score-val {
  color: #2563eb;
}

.draw-box .score-val {
  color: #555;
}

.status-banner {
  text-align: center;
  font-size: 28rpx;
  font-weight: 600;
  color: #333;
  background: #fff;
  padding: 18rpx;
  border-radius: 14rpx;
  margin-bottom: 22rpx;
}

.status-banner.win-x {
  background: #fdebec;
  color: #e4393c;
}

.status-banner.win-o {
  background: #eff6ff;
  color: #2563eb;
}

.status-banner.draw {
  background: #f3f4f6;
  color: #444;
}

.board-wrap {
  display: flex;
  justify-content: center;
  margin-bottom: 28rpx;
}

.board {
  width: 600rpx;
  height: 600rpx;
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  grid-template-rows: repeat(3, 1fr);
  gap: 14rpx;
  background: #475569;
  padding: 16rpx;
  border-radius: 24rpx;
  border: 4rpx solid #334155;
  box-sizing: border-box;
}

.cell {
  background: #ffffff;
  border: 3rpx solid #64748b;
  border-radius: 14rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 4rpx 10rpx rgba(0, 0, 0, 0.08);
}

.cell-symbol {
  font-size: 84rpx;
  font-weight: 800;
}

.cell-x .cell-symbol {
  color: #e4393c;
}

.cell-o .cell-symbol {
  color: #2563eb;
}

.cell-win {
  background: #fff7ed;
  border: 4rpx solid #f59e0b;
}

.action-bar {
  display: flex;
  gap: 20rpx;
}

.btn-outline {
  flex: 1;
  text-align: center;
  padding: 22rpx 0;
  border-radius: 16rpx;
  border: 2rpx solid #e4393c;
  color: #e4393c;
  background: #fff;
  font-size: 28rpx;
  font-weight: 600;
}

.btn-primary {
  flex: 1;
  text-align: center;
  padding: 22rpx 0;
  border-radius: 16rpx;
  background: #e4393c;
  color: #fff;
  font-size: 28rpx;
  font-weight: 600;
}
</style>
