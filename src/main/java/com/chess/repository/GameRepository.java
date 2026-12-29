package com.chess.repository;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.chess.model.GameResult;
import com.chess.model.GameState;
import com.chess.model.GameStatus;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class GameRepository {

    private static final String GAME_KEY_PREFIX = "game:";
    private static final String ACTIVE_GAMES_KEY = "games:active";

    private final StringRedisTemplate redisTemplate;
    private final HashOperations<String, String, String> hashOps;

    public GameRepository(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.hashOps = redisTemplate.opsForHash();
    }

    private String gameKey(String gameId) {
        return GAME_KEY_PREFIX + gameId;
    }

    public void save(GameState state) throws DataAccessException {
        String key = gameKey(state.getGameId());

        Map<String, String> map = new HashMap<>();
        map.put("gameId", state.getGameId());
        map.put("fen", state.getFen());
        map.put("whitePlayerId", state.getWhitePlayerId());
        map.put("blackPlayerId", state.getBlackPlayerId());
        map.put("activeColor", state.getActiveColor());
        map.put("whiteMs", Long.toString(state.getWhiteMs()));
        map.put("blackMs", Long.toString(state.getBlackMs()));
        map.put("turnStartedAt", Long.toString(state.getTurnStartedAt()));
        map.put("status", state.getStatus() != null ? state.getStatus().name() : null);
        map.put("result", state.getResult() != null ? state.getResult().name() : null);
        map.put("timeControlMs", Long.toString(state.getTimeControlMs()));
        if (state.getMoveHistory() != null && !state.getMoveHistory().isEmpty()) {
            map.put("moveHistory", String.join(",", state.getMoveHistory()));
        } else {
            map.put("moveHistory", "");
        }

        // Remove null values to avoid Redis storing literal "null"
        map.values().removeIf(v -> v == null);

        hashOps.putAll(key, map);

        // Maintain active games set
        if (state.getStatus() == GameStatus.IN_PROGRESS) {
            addActiveGame(state.getGameId());
        } else if (state.getStatus() == GameStatus.FINISHED) {
            removeActiveGame(state.getGameId());
        }

        // TTL: finished games live for 2 hours, active games have no TTL
        if (state.getStatus() == GameStatus.FINISHED) {
            redisTemplate.expire(key, Duration.ofHours(2));
        } else {
            redisTemplate.persist(key);
        }
    }

    public Optional<GameState> findById(String gameId) {
        String key = gameKey(gameId);
        Map<String, String> map = hashOps.entries(key);
        if (map == null || map.isEmpty()) {
            return Optional.empty();
        }

        GameState state = new GameState();
        state.setGameId(map.get("gameId"));
        state.setFen(map.get("fen"));
        state.setWhitePlayerId(map.get("whitePlayerId"));
        state.setBlackPlayerId(map.get("blackPlayerId"));
        state.setActiveColor(map.get("activeColor"));
        state.setTimeControlMs(parseLong(map.get("timeControlMs"), 0L));
        state.setWhiteMs(parseLong(map.get("whiteMs"), 0L));
        state.setBlackMs(parseLong(map.get("blackMs"), 0L));
        state.setTurnStartedAt(parseLong(map.get("turnStartedAt"), 0L));

        String statusStr = map.get("status");
        if (statusStr != null) {
            state.setStatus(GameStatus.valueOf(statusStr));
        }
        String resultStr = map.get("result");
        if (resultStr != null) {
            state.setResult(GameResult.valueOf(resultStr));
        }

        String historyStr = map.get("moveHistory");
        List<String> history = new ArrayList<>();
        if (historyStr != null && !historyStr.isEmpty()) {
            for (String move : historyStr.split(",")) {
                if (!move.isEmpty()) {
                    history.add(move);
                }
            }
        }
        state.setMoveHistory(history);

        return Optional.of(state);
    }

    public void delete(String gameId) {
        redisTemplate.delete(gameKey(gameId));
        removeActiveGame(gameId);
    }

    public void addActiveGame(String gameId) {
        redisTemplate.opsForSet().add(ACTIVE_GAMES_KEY, gameId);
    }

    public void removeActiveGame(String gameId) {
        redisTemplate.opsForSet().remove(ACTIVE_GAMES_KEY, gameId);
    }

    public Set<String> getActiveGameIds() {
        Set<String> members = redisTemplate.opsForSet().members(ACTIVE_GAMES_KEY);
        return members != null ? members : new HashSet<>();
    }

    /**
     * Batch load multiple game states. Uses Redis pipelining under the hood for efficiency.
     */
    public List<GameState> batchLoad(Set<String> gameIds) {
        List<GameState> result = new ArrayList<>();
        if (gameIds == null || gameIds.isEmpty()) {
            return result;
        }

        List<Object> rawList = redisTemplate.executePipelined((RedisCallback<Object>) connection -> {
            for (String id : gameIds) {
                String key = gameKey(id);
                byte[] keyBytes = redisTemplate.getStringSerializer().serialize(key);
                connection.hGetAll(keyBytes);
            }
            return null;
        });

        for (Object raw : rawList) {
            if (!(raw instanceof Map)) {
                continue;
            }
            @SuppressWarnings("unchecked")
            Map<String, String> map = (Map<String, String>) raw;
            if (map.isEmpty()) {
                continue;
            }

            GameState state = new GameState();
            state.setGameId(map.get("gameId"));
            state.setFen(map.get("fen"));
            state.setWhitePlayerId(map.get("whitePlayerId"));
            state.setBlackPlayerId(map.get("blackPlayerId"));
            state.setActiveColor(map.get("activeColor"));
            state.setTimeControlMs(parseLong(map.get("timeControlMs"), 0L));
            state.setWhiteMs(parseLong(map.get("whiteMs"), 0L));
            state.setBlackMs(parseLong(map.get("blackMs"), 0L));
            state.setTurnStartedAt(parseLong(map.get("turnStartedAt"), 0L));

            String statusStr = map.get("status");
            if (statusStr != null) {
                state.setStatus(GameStatus.valueOf(statusStr));
            }
            String resultStr = map.get("result");
            if (resultStr != null) {
                state.setResult(GameResult.valueOf(resultStr));
            }

            String historyStr = map.get("moveHistory");
            List<String> history = new ArrayList<>();
            if (historyStr != null && !historyStr.isEmpty()) {
                for (String move : historyStr.split(",")) {
                    if (!move.isEmpty()) {
                        history.add(move);
                    }
                }
            }
            state.setMoveHistory(history);

            result.add(state);
        }

        return result;
    }

    private long parseLong(String value, long defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }
}

