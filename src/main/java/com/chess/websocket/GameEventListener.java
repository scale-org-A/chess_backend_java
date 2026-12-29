package com.chess.websocket;

import java.nio.charset.StandardCharsets;

import com.chess.service.BroadcastService;
import com.chess.service.BroadcastService.GameEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

@Component
public class GameEventListener implements MessageListener {

    private static final Logger log = LoggerFactory.getLogger(GameEventListener.class);

    private final BroadcastService broadcastService;
    private final ObjectMapper objectMapper;

    public GameEventListener(BroadcastService broadcastService, ObjectMapper objectMapper) {
        this.broadcastService = broadcastService;
        this.objectMapper = objectMapper;
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            String json = new String(message.getBody(), StandardCharsets.UTF_8);
            GameEvent event = objectMapper.readValue(json, GameEvent.class);
            broadcastService.handleGameEvent(event);
        } catch (Exception e) {
            log.error("Failed to handle game event from Redis", e);
        }
    }
}

