package com.chess.service;

import com.chess.model.GameResult;
import com.chess.model.GameState;
import com.chess.model.GameUpdateMessage;
import com.chess.model.Move;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
public class BroadcastService {

    private static final Logger log = LoggerFactory.getLogger(BroadcastService.class);
    private static final String GAME_EVENTS_CHANNEL = "chess:game-events";

    private final SimpMessagingTemplate messagingTemplate;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public BroadcastService(SimpMessagingTemplate messagingTemplate,
                            StringRedisTemplate redisTemplate,
                            ObjectMapper objectMapper) {
        this.messagingTemplate = messagingTemplate;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public void broadcastGameState(String gameId, GameState state, Move lastMove) {
        long now = System.currentTimeMillis();

        GameUpdateMessage payload = new GameUpdateMessage();
        payload.setFen(state.getFen());
        payload.setActiveColor(state.getActiveColor());
        payload.setWhiteMs(state.getWhiteMs());
        payload.setBlackMs(state.getBlackMs());
        payload.setLastUpdated(now);
        payload.setStatus(state.getStatus() != null ? state.getStatus().name() : null);
        payload.setGameOver(state.getStatus() != null && state.getStatus().name().equals("FINISHED"));
        payload.setWinner(mapWinner(state.getResult()));
        payload.setLastMove(lastMove);

        GameEvent event = new GameEvent();
        event.setGameId(gameId);
        event.setUpdate(payload);

        try {
            String json = objectMapper.writeValueAsString(event);
            redisTemplate.convertAndSend(GAME_EVENTS_CHANNEL, json);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize game event for gameId={}", gameId, e);
            // Fallback to local send to avoid dropping updates entirely.
            messagingTemplate.convertAndSend("/topic/game/" + gameId, payload);
        }
    }

    public void handleGameEvent(GameEvent event) {
        if (event == null || event.getGameId() == null || event.getUpdate() == null) {
            return;
        }
        messagingTemplate.convertAndSend("/topic/game/" + event.getGameId(), event.getUpdate());
    }

    public void broadcastNotification(String playerId, Object payload) {
        messagingTemplate.convertAndSend("/topic/player/" + playerId + "/notifications", payload);
    }

    private String mapWinner(GameResult result) {
        if (result == null) {
            return null;
        }
        return switch (result) {
            case WHITE_WIN -> "white";
            case BLACK_WIN -> "black";
            default -> null;
        };
    }

    public static class GameEvent {
        private String gameId;
        private GameUpdateMessage update;

        public String getGameId() {
            return gameId;
        }

        public void setGameId(String gameId) {
            this.gameId = gameId;
        }

        public GameUpdateMessage getUpdate() {
            return update;
        }

        public void setUpdate(GameUpdateMessage update) {
            this.update = update;
        }
    }
}

