package com.chess.controller;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import com.chess.exception.GameNotFoundException;
import com.chess.exception.InvalidMoveException;
import com.chess.exception.NotYourTurnException;
import com.chess.model.Move;
import com.chess.service.GameService;
import com.chess.websocket.WebSocketEventListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

@Controller
public class GameWebSocketController {

    private static final Logger log = LoggerFactory.getLogger(GameWebSocketController.class);

    private final GameService gameService;
    private final SimpMessagingTemplate messagingTemplate;
    private final WebSocketEventListener webSocketEventListener;

    public GameWebSocketController(GameService gameService,
                                   SimpMessagingTemplate messagingTemplate,
                                   WebSocketEventListener webSocketEventListener) {
        this.gameService = gameService;
        this.messagingTemplate = messagingTemplate;
        this.webSocketEventListener = webSocketEventListener;
    }

    @MessageMapping("/game/{gameId}/move")
    public void handleMove(@DestinationVariable("gameId") String gameId,
                           Move move,
                           SimpMessageHeaderAccessor headers) {
        String playerId = (String) headers.getSessionAttributes().get("playerId");
        gameService.processMove(gameId, playerId, move);
    }

    @MessageMapping("/game/{gameId}/draw-offer")
    public void handleDrawOffer(@DestinationVariable("gameId") String gameId,
                                SimpMessageHeaderAccessor headers) {
        // Draw offer handling will be added in a later phase.
    }

    @MessageMapping("/game/{gameId}/ping")
    public void handlePing(@DestinationVariable("gameId") String gameId,
                           SimpMessageHeaderAccessor headers) {
        String playerId = (String) headers.getSessionAttributes().get("playerId");
        if (playerId == null) {
            return;
        }

        // Mark reconnected and cancel any pending abandonment
        webSocketEventListener.cancelPendingDisconnect(playerId);
        // PlayerRepository connected flag is updated in the connect listener
    }

    @MessageExceptionHandler({InvalidMoveException.class, NotYourTurnException.class, GameNotFoundException.class,
            IllegalArgumentException.class, IllegalStateException.class})
    public void handleGameExceptions(Exception ex, SimpMessageHeaderAccessor headers) {
        String playerId = headers.getSessionAttributes() != null
                ? (String) headers.getSessionAttributes().get("playerId")
                : null;
        if (playerId == null) {
            return;
        }

        Map<String, Object> payload = new HashMap<>();
        payload.put("timestamp", Instant.now().toEpochMilli());
        payload.put("type", "GAME_ERROR");
        payload.put("error", ex.getMessage());
        payload.put("errorType", ex.getClass().getSimpleName());

        messagingTemplate.convertAndSend("/topic/player/" + playerId + "/errors", payload);
    }

    @MessageExceptionHandler(Exception.class)
    public void handleUnexpected(Exception ex, SimpMessageHeaderAccessor headers) {
        String playerId = headers.getSessionAttributes() != null
                ? (String) headers.getSessionAttributes().get("playerId")
                : null;
        log.error("Unexpected WebSocket error for playerId={}", playerId, ex);

        if (playerId == null) {
            return;
        }

        Map<String, Object> payload = new HashMap<>();
        payload.put("timestamp", Instant.now().toEpochMilli());
        payload.put("type", "GAME_ERROR");
        payload.put("error", "Internal server error");
        payload.put("errorType", "InternalError");

        messagingTemplate.convertAndSend("/topic/player/" + playerId + "/errors", payload);
    }
}

