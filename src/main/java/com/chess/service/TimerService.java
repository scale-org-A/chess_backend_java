package com.chess.service;

import java.util.concurrent.locks.ReentrantLock;

import com.chess.entity.GameHistory;
import com.chess.model.GameResult;
import com.chess.model.GameState;
import com.chess.model.GameStatus;
import com.chess.repository.GameRepository;
import com.chess.repository.PlayerRepository;
import org.springframework.stereotype.Service;

@Service
public class TimerService {

    private final GameRepository gameRepository;
    private final PlayerRepository playerRepository;
    private final BroadcastService broadcastService;
    private final GameLockManager gameLockManager;
    private final GameHistoryService gameHistoryService;

    public TimerService(GameRepository gameRepository,
                        PlayerRepository playerRepository,
                        BroadcastService broadcastService,
                        GameLockManager gameLockManager,
                        GameHistoryService gameHistoryService) {
        this.gameRepository = gameRepository;
        this.playerRepository = playerRepository;
        this.broadcastService = broadcastService;
        this.gameLockManager = gameLockManager;
        this.gameHistoryService = gameHistoryService;
    }

    /**
     * Update the remaining time for the player who just moved.
     * This should be called while the game-specific lock is held and
     * before the active color is switched to the next player.
     */
    public void recordMove(GameState state) {
        if (state.getStatus() != GameStatus.IN_PROGRESS) {
            return;
        }

        long turnStartedAt = state.getTurnStartedAt();
        if (turnStartedAt <= 0L) {
            state.setTurnStartedAt(System.currentTimeMillis());
            return;
        }

        long now = System.currentTimeMillis();
        long elapsed = now - turnStartedAt;
        if (elapsed < 0L) {
            elapsed = 0L;
        }

        String previousColor = state.getActiveColor();
        if ("white".equals(previousColor)) {
            long remaining = state.getWhiteMs() - elapsed;
            state.setWhiteMs(Math.max(remaining, 0L));
        } else if ("black".equals(previousColor)) {
            long remaining = state.getBlackMs() - elapsed;
            state.setBlackMs(Math.max(remaining, 0L));
        }

        state.setTurnStartedAt(now);
    }

    /**
     * Check whether the active player's clock has expired for the given game.
     * If so, finish the game on timeout, persist the result, and broadcast the update.
     */
    public void checkTimeout(GameState snapshot) {
        String gameId = snapshot.getGameId();
        if (gameId == null) {
            return;
        }

        ReentrantLock lock = gameLockManager.lockForGame(gameId);
        lock.lock();
        try {
            GameState state = gameRepository.findById(gameId).orElse(null);
            if (state == null) {
                return;
            }

            if (state.getStatus() != GameStatus.IN_PROGRESS) {
                return;
            }

            long turnStartedAt = state.getTurnStartedAt();
            if (turnStartedAt <= 0L) {
                return;
            }

            long now = System.currentTimeMillis();
            long elapsed = now - turnStartedAt;
            if (elapsed < 0L) {
                elapsed = 0L;
            }

            String activeColor = state.getActiveColor();
            if (activeColor == null) {
                return;
            }

            long remaining;
            if ("white".equals(activeColor)) {
                remaining = state.getWhiteMs() - elapsed;
            } else if ("black".equals(activeColor)) {
                remaining = state.getBlackMs() - elapsed;
            } else {
                return;
            }

            if (remaining > 0L) {
                return;
            }

            // Time is up for the active player. Set their clock to zero and declare the opponent winner.
            if ("white".equals(activeColor)) {
                state.setWhiteMs(0L);
                state.setResult(GameResult.BLACK_WIN);
            } else {
                state.setBlackMs(0L);
                state.setResult(GameResult.WHITE_WIN);
            }

            state.setStatus(GameStatus.FINISHED);

            // Clear players' current game references
            if (state.getWhitePlayerId() != null) {
                playerRepository.clearCurrentGameId(state.getWhitePlayerId());
            }
            if (state.getBlackPlayerId() != null) {
                playerRepository.clearCurrentGameId(state.getBlackPlayerId());
            }

            gameRepository.save(state);

            // No lastMove for timeout
            broadcastService.broadcastGameState(gameId, state, null);

            // Fire-and-forget history write for timeout
            gameHistoryService.recordHistory(state, GameHistory.Reason.TIMEOUT);
        } finally {
            lock.unlock();
        }
    }
}

