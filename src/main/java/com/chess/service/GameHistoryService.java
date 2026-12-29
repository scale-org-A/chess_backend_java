package com.chess.service;

import com.chess.entity.GameHistory;
import com.chess.entity.User;
import com.chess.model.GameResult;
import com.chess.model.GameState;
import com.chess.repository.GameHistoryRepository;
import com.chess.repository.UserRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class GameHistoryService {

    private static final Logger log = LoggerFactory.getLogger(GameHistoryService.class);

    private final GameHistoryRepository gameHistoryRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    public GameHistoryService(GameHistoryRepository gameHistoryRepository,
                              UserRepository userRepository,
                              ObjectMapper objectMapper) {
        this.gameHistoryRepository = gameHistoryRepository;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
    }

    public void recordHistory(GameState state, GameHistory.Reason reason) {
        if (state == null || state.getGameId() == null) {
            return;
        }
        try {
            GameHistory history = new GameHistory();

            User white = resolveUser(state.getWhitePlayerId());
            User black = resolveUser(state.getBlackPlayerId());
            if (white == null || black == null) {
                log.warn("Skipping GameHistory for gameId={} because user not found (white={}, black={})",
                        state.getGameId(), state.getWhitePlayerId(), state.getBlackPlayerId());
                return;
            }

            history.setWhitePlayer(white);
            history.setBlackPlayer(black);
            history.setWinner(mapWinner(state.getResult()));
            history.setReason(reason);

            List<String> moves = state.getMoveHistory() != null ? state.getMoveHistory() : Collections.emptyList();
            String movesJson = objectMapper.writeValueAsString(moves);
            history.setMoveHistoryJson(movesJson);

            history.setGameId(state.getGameId());
            history.setTimeControlMs(state.getTimeControlMs());

            // Approximate startedAt using first known turn start if present, else now
            long startedAtMillis = state.getTurnStartedAt() > 0 ? state.getTurnStartedAt() : System.currentTimeMillis();
            history.setStartedAt(Instant.ofEpochMilli(startedAtMillis));
            history.setEndedAt(Instant.now());

            gameHistoryRepository.save(history);
        } catch (JsonProcessingException ex) {
            log.error("Failed to serialize move history for gameId={}", state.getGameId(), ex);
        } catch (Exception ex) {
            log.error("Failed to persist GameHistory for gameId={}", state.getGameId(), ex);
        }
    }

    private User resolveUser(String id) {
        if (id == null) {
            return null;
        }
        try {
            UUID uuid = UUID.fromString(id);
            return userRepository.findById(uuid).orElse(null);
        } catch (IllegalArgumentException ex) {
            log.warn("Invalid UUID for user id={}", id);
            return null;
        }
    }

    public Optional<GameHistory> getLatestHistoryForGame(String gameId) {
        if (gameId == null || gameId.isBlank()) {
            return Optional.empty();
        }
        List<GameHistory> list = gameHistoryRepository.findByGameIdOrderByEndedAtDesc(gameId);
        if (list == null || list.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(list.get(0));
    }

    public List<MoveResponse> parseMoves(String moveHistoryJson) {
        if (moveHistoryJson == null || moveHistoryJson.isBlank()) {
            return Collections.emptyList();
        }
        try {
            List<String> rawMoves = objectMapper.readValue(
                    moveHistoryJson, new TypeReference<List<String>>() {});
            if (rawMoves == null) {
                return Collections.emptyList();
            }
            return rawMoves.stream()
                    .filter(m -> m != null && m.length() >= 4)
                    .map(this::toMoveResponse)
                    .toList();
        } catch (Exception ex) {
            log.error("Failed to parse move history JSON", ex);
            return Collections.emptyList();
        }
    }

    private MoveResponse toMoveResponse(String lan) {
        String from = lan.substring(0, 2);
        String to = lan.substring(2, 4);
        String promotion = lan.length() > 4 ? lan.substring(4) : null;
        return new MoveResponse(from, to, promotion);
    }

    public static class MoveResponse {
        private final String from;
        private final String to;
        private final String promotion;

        public MoveResponse(String from, String to, String promotion) {
            this.from = from;
            this.to = to;
            this.promotion = promotion;
        }

        public String getFrom() {
            return from;
        }

        public String getTo() {
            return to;
        }

        public String getPromotion() {
            return promotion;
        }
    }

    private GameHistory.Winner mapWinner(GameResult result) {
        if (result == null) {
            return GameHistory.Winner.DRAW;
        }
        return switch (result) {
            case WHITE_WIN -> GameHistory.Winner.WHITE;
            case BLACK_WIN -> GameHistory.Winner.BLACK;
            default -> GameHistory.Winner.DRAW;
        };
    }
}

