package com.chess.service;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;

import com.chess.exception.GameNotFoundException;
import com.chess.exception.InvalidMoveException;
import com.chess.exception.NotYourTurnException;
import com.chess.entity.GameHistory;
import com.chess.model.GameResult;
import com.chess.model.GameState;
import com.chess.model.GameStatus;
import com.chess.model.Move;
import com.chess.model.Player;
import com.chess.repository.GameRepository;
import com.chess.repository.PlayerRepository;
import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.move.MoveList;
import org.springframework.stereotype.Service;

@Service
public class GameService {

    private final GameRepository gameRepository;
    private final PlayerRepository playerRepository;
    private final BroadcastService broadcastService;
    private final GameLockManager gameLockManager;
    private final TimerService timerService;
    private final GameHistoryService gameHistoryService;

    public GameService(GameRepository gameRepository,
                       PlayerRepository playerRepository,
                       BroadcastService broadcastService,
                       GameLockManager gameLockManager,
                       TimerService timerService,
                       GameHistoryService gameHistoryService) {
        this.gameRepository = gameRepository;
        this.playerRepository = playerRepository;
        this.broadcastService = broadcastService;
        this.gameLockManager = gameLockManager;
        this.timerService = timerService;
        this.gameHistoryService = gameHistoryService;
    }

    private ReentrantLock lockForGame(String gameId) {
        return gameLockManager.lockForGame(gameId);
    }

    public GameState createGame(String playerId, long timeControlMs) {
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new IllegalArgumentException("Player not found: " + playerId));

        Board board = new Board();
        String fen = board.getFen();

        long now = System.currentTimeMillis();

        GameState state = new GameState();
        state.setGameId(java.util.UUID.randomUUID().toString());
        state.setFen(fen);
        state.setWhitePlayerId(player.getPlayerId());
        state.setBlackPlayerId(null);
        state.setActiveColor("white");
        state.setWhiteMs(timeControlMs);
        state.setBlackMs(timeControlMs);
        state.setTurnStartedAt(now);
        state.setStatus(GameStatus.WAITING);
        state.setResult(null);
        state.setTimeControlMs(timeControlMs);

        gameRepository.save(state);
        playerRepository.setCurrentGameId(player.getPlayerId(), state.getGameId());

        return state;
    }

    public GameState joinGame(String gameId, String playerId) {
        ReentrantLock lock = lockForGame(gameId);
        lock.lock();
        try {
            GameState state = gameRepository.findById(gameId)
                    .orElseThrow(() -> new GameNotFoundException(gameId));

            if (state.getStatus() != GameStatus.WAITING || state.getBlackPlayerId() != null) {
                throw new IllegalStateException("Game is not available to join");
            }

            state.setBlackPlayerId(playerId);
            state.setStatus(GameStatus.IN_PROGRESS);
            state.setActiveColor("white");
            state.setTurnStartedAt(System.currentTimeMillis());

            gameRepository.save(state);
            playerRepository.setCurrentGameId(state.getWhitePlayerId(), gameId);
            playerRepository.setCurrentGameId(state.getBlackPlayerId(), gameId);

            return state;
        } finally {
            lock.unlock();
        }
    }

    public Optional<GameState> getGame(String gameId) {
        return gameRepository.findById(gameId);
    }

    public void resign(String gameId, String playerId) {
        ReentrantLock lock = lockForGame(gameId);
        lock.lock();
        try {
            GameState state = gameRepository.findById(gameId)
                    .orElseThrow(() -> new GameNotFoundException(gameId));

            if (state.getStatus() != GameStatus.IN_PROGRESS) {
                return;
            }

            boolean isWhite = playerId.equals(state.getWhitePlayerId());
            if (!isWhite && !playerId.equals(state.getBlackPlayerId())) {
                throw new IllegalArgumentException("Player is not part of this game");
            }

            state.setStatus(GameStatus.FINISHED);
            state.setResult(isWhite ? GameResult.BLACK_WIN : GameResult.WHITE_WIN);

            gameRepository.save(state);
            clearPlayersCurrentGame(state);

            // Broadcast final state (no lastMove on resign)
            broadcastService.broadcastGameState(gameId, state, null);

            // Fire-and-forget history write
            gameHistoryService.recordHistory(state, GameHistory.Reason.RESIGNATION);
        } finally {
            lock.unlock();
        }
    }

    public GameState processMove(String gameId, String playerId, Move move) {
        ReentrantLock lock = lockForGame(gameId);
        lock.lock();
        try {
            GameState state = gameRepository.findById(gameId)
                    .orElseThrow(() -> new GameNotFoundException(gameId));

            if (state.getStatus() != GameStatus.IN_PROGRESS) {
                throw new InvalidMoveException("Game is not in progress");
            }

            String moverColor = resolvePlayerColor(state, playerId);
            if (!moverColor.equals(state.getActiveColor())) {
                throw new NotYourTurnException("It is not your turn");
            }

            Board board = new Board();
            board.loadFromFen(state.getFen());

            String moveString = buildMoveString(move);
            Side side = "white".equals(moverColor) ? Side.WHITE : Side.BLACK;
            com.github.bhlangonijr.chesslib.move.Move chessMove =
                    new com.github.bhlangonijr.chesslib.move.Move(moveString, side);

            if (!board.isMoveLegal(chessMove, true)) {
                throw new InvalidMoveException("Illegal move");
            }

            board.doMove(chessMove);

            // Update timers for the player who just moved
            timerService.recordMove(state);

            // Update FEN and active color from board
            state.setFen(board.getFen());
            state.setActiveColor(board.getSideToMove() == Side.WHITE ? "white" : "black");

            // Append to move history in LAN-like format (e2e4, a7a8q, etc.)
            List<String> history = state.getMoveHistory();
            history.add(moveString);

            // Determine game over conditions
            if (board.isMated()) {
                state.setStatus(GameStatus.FINISHED);
                // The side who just moved is the winner
                state.setResult("white".equals(moverColor) ? GameResult.WHITE_WIN : GameResult.BLACK_WIN);
                clearPlayersCurrentGame(state);
                gameRepository.save(state);
                broadcastService.broadcastGameState(gameId, state, move);
                gameHistoryService.recordHistory(state, GameHistory.Reason.CHECKMATE);
                return state;
            } else if (board.isStaleMate() || board.isDraw()) {
                state.setStatus(GameStatus.FINISHED);
                state.setResult(GameResult.DRAW);
                clearPlayersCurrentGame(state);
                gameRepository.save(state);
                broadcastService.broadcastGameState(gameId, state, move);
                gameHistoryService.recordHistory(state, GameHistory.Reason.DRAW);
                return state;
            } else {
                state.setStatus(GameStatus.IN_PROGRESS);
            }

            gameRepository.save(state);

            // Broadcast to both players
            broadcastService.broadcastGameState(gameId, state, move);

            return state;
        } finally {
            lock.unlock();
        }
    }

    /**
     * End a game because one player has abandoned (disconnected and did not return in time).
     * The opponent is declared the winner. If the game is not in progress anymore, this is a no-op.
     */
    public void endGameAbandoned(String gameId, String disconnectedPlayerId) {
        ReentrantLock lock = lockForGame(gameId);
        lock.lock();
        try {
            GameState state = gameRepository.findById(gameId)
                    .orElseThrow(() -> new GameNotFoundException(gameId));

            if (state.getStatus() != GameStatus.IN_PROGRESS) {
                return;
            }

            String whiteId = state.getWhitePlayerId();
            String blackId = state.getBlackPlayerId();

            boolean isWhite = disconnectedPlayerId != null && disconnectedPlayerId.equals(whiteId);
            boolean isBlack = disconnectedPlayerId != null && disconnectedPlayerId.equals(blackId);

            if (!isWhite && !isBlack) {
                // Disconnected player is not part of this game; nothing to do.
                return;
            }

            if (isWhite) {
                state.setResult(GameResult.BLACK_WIN);
            } else {
                state.setResult(GameResult.WHITE_WIN);
            }
            state.setStatus(GameStatus.FINISHED);

            gameRepository.save(state);
            clearPlayersCurrentGame(state);

            // No last move on abandonment
            broadcastService.broadcastGameState(gameId, state, null);

            // Treat abandonment as resignation for history purposes
            gameHistoryService.recordHistory(state, GameHistory.Reason.RESIGNATION);
        } finally {
            lock.unlock();
        }
    }

    private void clearPlayersCurrentGame(GameState state) {
        if (state.getWhitePlayerId() != null) {
            playerRepository.clearCurrentGameId(state.getWhitePlayerId());
        }
        if (state.getBlackPlayerId() != null) {
            playerRepository.clearCurrentGameId(state.getBlackPlayerId());
        }
    }

    private String resolvePlayerColor(GameState state, String playerId) {
        if (playerId.equals(state.getWhitePlayerId())) {
            return "white";
        }
        if (playerId.equals(state.getBlackPlayerId())) {
            return "black";
        }
        throw new IllegalArgumentException("Player is not part of this game");
    }

    private String buildMoveString(Move move) {
        StringBuilder sb = new StringBuilder();
        sb.append(move.getFrom());
        sb.append(move.getTo());
        if (move.getPromotion() != null && !move.getPromotion().isBlank()) {
            sb.append(move.getPromotion());
        }
        return sb.toString();
    }
}

