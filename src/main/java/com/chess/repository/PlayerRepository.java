package com.chess.repository;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import com.chess.model.Player;

@Repository
public class PlayerRepository {

    private static final String PLAYER_KEY_PREFIX = "player:";
    private static final String USERNAME_INDEX_PREFIX = "player:username:";

    private final StringRedisTemplate redisTemplate;
    private final HashOperations<String, String, String> hashOps;

    public PlayerRepository(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.hashOps = redisTemplate.opsForHash();
    }

    private String playerKey(String playerId) {
        return PLAYER_KEY_PREFIX + playerId;
    }

    private String usernameIndexKey(String username) {
        return USERNAME_INDEX_PREFIX + username.toLowerCase();
    }

    public void save(Player player) {
        String key = playerKey(player.getPlayerId());
        Map<String, String> map = new HashMap<>();
        map.put("playerId", player.getPlayerId());
        map.put("username", player.getUsername());
        map.put("currentGameId", player.getCurrentGameId());
        map.put("connected", Boolean.toString(player.isConnected()));
        map.values().removeIf(v -> v == null);

        hashOps.putAll(key, map);

        // Maintain username -> playerId index
        if (player.getUsername() != null) {
            redisTemplate.opsForValue().set(usernameIndexKey(player.getUsername()), player.getPlayerId());
        }
    }

    public Optional<Player> findById(String playerId) {
        Map<String, String> map = hashOps.entries(playerKey(playerId));
        if (map == null || map.isEmpty()) {
            return Optional.empty();
        }

        Player player = new Player();
        player.setPlayerId(map.get("playerId"));
        player.setUsername(map.get("username"));
        player.setCurrentGameId(map.get("currentGameId"));
        player.setConnected(Boolean.parseBoolean(map.getOrDefault("connected", "false")));
        return Optional.of(player);
    }

    public Optional<Player> findByUsername(String username) {
        String id = redisTemplate.opsForValue().get(usernameIndexKey(username));
        if (id == null) {
            return Optional.empty();
        }
        return findById(id);
    }

    public void setCurrentGameId(String playerId, String gameId) {
        hashOps.put(playerKey(playerId), "currentGameId", gameId);
    }

    public void clearCurrentGameId(String playerId) {
        hashOps.delete(playerKey(playerId), "currentGameId");
    }

    public void setConnected(String playerId, boolean connected) {
        hashOps.put(playerKey(playerId), "connected", Boolean.toString(connected));
    }
}

