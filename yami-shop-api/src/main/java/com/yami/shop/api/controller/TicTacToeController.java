package com.yami.shop.api.controller;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.yami.shop.common.exception.YamiShopBindException;
import com.yami.shop.common.response.ServerResponseEntity;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 井字棋小游戏后端接口（支持双人对战 PVP & 人机对战 PVE 含 Minimax 极小化极大算法）
 */
@RestController
@RequestMapping("/game/tictactoe")
@Tag(name = "井字棋小游戏接口")
public class TicTacToeController {

    private static final int[][] WIN_LINES = {
            {0, 1, 2}, {3, 4, 5}, {6, 7, 8},
            {0, 3, 6}, {1, 4, 7}, {2, 5, 8},
            {0, 4, 8}, {2, 4, 6}
    };

    private final Map<String, GameState> games = new ConcurrentHashMap<>();
    private final AtomicInteger xWins = new AtomicInteger(0);
    private final AtomicInteger oWins = new AtomicInteger(0);
    private final AtomicInteger draws = new AtomicInteger(0);

    @PostMapping("/new")
    @Operation(summary = "创建新对局", description = "支持 mode: PVE(人机) / PVP(双人), difficulty: EASY / HARD, playerSymbol: X / O")
    public ServerResponseEntity<Map<String, Object>> newGame(@RequestBody(required = false) NewGameRequest req) {
        String mode = (req != null && "PVP".equalsIgnoreCase(req.getMode())) ? "PVP" : "PVE";
        String difficulty = (req != null && "EASY".equalsIgnoreCase(req.getDifficulty())) ? "EASY" : "HARD";
        String playerSymbol = (req != null && "O".equalsIgnoreCase(req.getPlayerSymbol())) ? "O" : "X";
        String aiSymbol = "X".equals(playerSymbol) ? "O" : "X";

        GameState state = new GameState();
        state.setGameId(IdUtil.fastSimpleUUID());
        state.setMode(mode);
        state.setDifficulty(difficulty);
        state.setPlayerSymbol(playerSymbol);
        state.setAiSymbol(aiSymbol);
        state.setCurrentTurn("X");
        state.setStatus("PLAYING");
        Arrays.fill(state.getBoard(), "");

        // 人机模式下若玩家执后手 O，则 AI 先手落子 X
        if ("PVE".equals(mode) && "O".equals(playerSymbol)) {
            int aiMove = computeAiMove(state.getBoard(), aiSymbol, playerSymbol, difficulty);
            if (aiMove >= 0) {
                state.getBoard()[aiMove] = aiSymbol;
                state.getHistory().add(aiMove);
                state.setCurrentTurn(playerSymbol);
            }
        }

        games.put(state.getGameId(), state);
        return ServerResponseEntity.success(toResponse(state));
    }

    @GetMapping("/state")
    @Operation(summary = "查询当前对局状态")
    public ServerResponseEntity<Map<String, Object>> getState(@RequestParam("gameId") String gameId) {
        GameState state = games.get(gameId);
        if (state == null) {
            throw new YamiShopBindException("对局不存在或已过期，请重新开局");
        }
        return ServerResponseEntity.success(toResponse(state));
    }

    @PostMapping("/move")
    @Operation(summary = "玩家落子", description = "index 范围 0-8，人机模式下自动触发 AI 落子并返回结果")
    public ServerResponseEntity<Map<String, Object>> makeMove(@RequestBody MoveRequest req) {
        if (req == null || StrUtil.isBlank(req.getGameId()) || req.getIndex() == null) {
            throw new YamiShopBindException("参数不完整");
        }
        GameState state = games.get(req.getGameId());
        if (state == null) {
            throw new YamiShopBindException("对局不存在或已过期");
        }
        synchronized (state) {
            if (!"PLAYING".equals(state.getStatus())) {
                return ServerResponseEntity.success(toResponse(state));
            }
            int idx = req.getIndex();
            if (idx < 0 || idx > 8) {
                throw new YamiShopBindException("落子位置无效(0-8)");
            }
            if (StrUtil.isNotBlank(state.getBoard()[idx])) {
                throw new YamiShopBindException("该格子已有棋子");
            }

            // 1. 玩家落子
            String turn = state.getCurrentTurn();
            state.getBoard()[idx] = turn;
            state.getHistory().add(idx);
            evaluateState(state);

            // 2. 若对局未结束，切换回合；PVE 模式下立即由 AI 落子
            if ("PLAYING".equals(state.getStatus())) {
                String nextTurn = "X".equals(turn) ? "O" : "X";
                state.setCurrentTurn(nextTurn);

                if ("PVE".equals(state.getMode()) && nextTurn.equals(state.getAiSymbol())) {
                    int aiMove = computeAiMove(state.getBoard(), state.getAiSymbol(), state.getPlayerSymbol(), state.getDifficulty());
                    if (aiMove >= 0) {
                        state.getBoard()[aiMove] = state.getAiSymbol();
                        state.getHistory().add(aiMove);
                        evaluateState(state);
                        if ("PLAYING".equals(state.getStatus())) {
                            state.setCurrentTurn(state.getPlayerSymbol());
                        }
                    }
                }
            }
            return ServerResponseEntity.success(toResponse(state));
        }
    }

    @PostMapping("/undo")
    @Operation(summary = "悔棋一步")
    public ServerResponseEntity<Map<String, Object>> undo(@RequestBody UndoRequest req) {
        if (req == null || StrUtil.isBlank(req.getGameId())) {
            throw new YamiShopBindException("gameId 不能为空");
        }
        GameState state = games.get(req.getGameId());
        if (state == null) {
            throw new YamiShopBindException("对局不存在");
        }
        synchronized (state) {
            if (!"PLAYING".equals(state.getStatus()) || state.getHistory().isEmpty()) {
                return ServerResponseEntity.success(toResponse(state));
            }
            int steps = "PVE".equals(state.getMode()) && state.getHistory().size() >= 2 ? 2 : 1;
            for (int i = 0; i < steps && !state.getHistory().isEmpty(); i++) {
                int lastIdx = state.getHistory().remove(state.getHistory().size() - 1);
                String removedSymbol = state.getBoard()[lastIdx];
                state.getBoard()[lastIdx] = "";
                state.setCurrentTurn(removedSymbol);
            }
            state.setWinLine(null);
            return ServerResponseEntity.success(toResponse(state));
        }
    }

    @GetMapping("/scoreboard")
    @Operation(summary = "获取全局战绩统计")
    public ServerResponseEntity<Map<String, Object>> scoreboard() {
        return ServerResponseEntity.success(buildScoreboard());
    }

    private void evaluateState(GameState state) {
        String[] b = state.getBoard();
        for (int[] line : WIN_LINES) {
            if (StrUtil.isNotBlank(b[line[0]])
                    && b[line[0]].equals(b[line[1]])
                    && b[line[1]].equals(b[line[2]])) {
                state.setWinLine(line);
                if ("X".equals(b[line[0]])) {
                    state.setStatus("X_WIN");
                    xWins.incrementAndGet();
                } else {
                    state.setStatus("O_WIN");
                    oWins.incrementAndGet();
                }
                return;
            }
        }
        boolean full = true;
        for (String cell : b) {
            if (StrUtil.isBlank(cell)) {
                full = false;
                break;
            }
        }
        if (full) {
            state.setStatus("DRAW");
            draws.incrementAndGet();
        }
    }

    private int computeAiMove(String[] board, String ai, String human, String difficulty) {
        List<Integer> empty = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            if (StrUtil.isBlank(board[i])) {
                empty.add(i);
            }
        }
        if (empty.isEmpty()) {
            return -1;
        }
        // 简单模式：50% 概率随机落子，50% 走最优解
        if ("EASY".equalsIgnoreCase(difficulty) && ThreadLocalRandom.current().nextBoolean()) {
            return empty.get(ThreadLocalRandom.current().nextInt(empty.size()));
        }
        // 开局空盘直接占中心，提升响应速度
        if (empty.size() == 9) {
            return 4;
        }

        int bestScore = Integer.MIN_VALUE;
        int bestMove = empty.get(0);
        for (int idx : empty) {
            board[idx] = ai;
            int score = minimax(board, 0, false, ai, human);
            board[idx] = "";
            if (score > bestScore) {
                bestScore = score;
                bestMove = idx;
            }
        }
        return bestMove;
    }

    private int minimax(String[] board, int depth, boolean isMaximizing, String ai, String human) {
        String winner = checkWinner(board);
        if (ai.equals(winner)) {
            return 10 - depth;
        }
        if (human.equals(winner)) {
            return depth - 10;
        }
        if (isBoardFull(board)) {
            return 0;
        }

        if (isMaximizing) {
            int best = Integer.MIN_VALUE;
            for (int i = 0; i < 9; i++) {
                if (StrUtil.isBlank(board[i])) {
                    board[i] = ai;
                    best = Math.max(best, minimax(board, depth + 1, false, ai, human));
                    board[i] = "";
                }
            }
            return best;
        } else {
            int best = Integer.MAX_VALUE;
            for (int i = 0; i < 9; i++) {
                if (StrUtil.isBlank(board[i])) {
                    board[i] = human;
                    best = Math.min(best, minimax(board, depth + 1, true, ai, human));
                    board[i] = "";
                }
            }
            return best;
        }
    }

    private String checkWinner(String[] b) {
        for (int[] line : WIN_LINES) {
            if (StrUtil.isNotBlank(b[line[0]])
                    && b[line[0]].equals(b[line[1]])
                    && b[line[1]].equals(b[line[2]])) {
                return b[line[0]];
            }
        }
        return null;
    }

    private boolean isBoardFull(String[] b) {
        for (String cell : b) {
            if (StrUtil.isBlank(cell)) {
                return false;
            }
        }
        return true;
    }

    private Map<String, Object> toResponse(GameState state) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("gameId", state.getGameId());
        map.put("mode", state.getMode());
        map.put("difficulty", state.getDifficulty());
        map.put("playerSymbol", state.getPlayerSymbol());
        map.put("aiSymbol", state.getAiSymbol());
        map.put("board", Arrays.asList(state.getBoard()));
        map.put("currentTurn", state.getCurrentTurn());
        map.put("status", state.getStatus());
        map.put("winLine", state.getWinLine() != null
                ? Arrays.stream(state.getWinLine()).boxed().toList()
                : List.of());
        map.put("moveCount", state.getHistory().size());
        map.put("scoreboard", buildScoreboard());
        return map;
    }

    private Map<String, Object> buildScoreboard() {
        Map<String, Object> score = new LinkedHashMap<>();
        score.put("xWins", xWins.get());
        score.put("oWins", oWins.get());
        score.put("draws", draws.get());
        return score;
    }

    @Data
    private static class GameState {
        private String gameId;
        private String mode;
        private String difficulty;
        private String playerSymbol;
        private String aiSymbol;
        private String[] board = new String[9];
        private String currentTurn;
        private String status;
        private int[] winLine;
        private List<Integer> history = new ArrayList<>();
    }

    @Data
    public static class NewGameRequest {
        private String mode;
        private String difficulty;
        private String playerSymbol;
    }

    @Data
    public static class MoveRequest {
        private String gameId;
        private Integer index;
    }

    @Data
    public static class UndoRequest {
        private String gameId;
    }
}
