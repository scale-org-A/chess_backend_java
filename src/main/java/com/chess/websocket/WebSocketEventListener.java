package com.chess.websocket;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

import com.chess.model.Player;
import com.chess.repository.PlayerRepository;
import com.chess.service.GameService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

@Component
public class WebSocketEventListener {

    private static final Logger log = LoggerFactory.getLogger(WebSocketEventListener.class);

    private final PlayerRepository playerRepository;
    private final GameService gameService;
    private final ThreadPoolTaskScheduler gameTimerTaskScheduler;

    /**
     * Pending abandonment tasks keyed by playerId.
     */
    private final Map<String, ScheduledFuture<?>> disconnectTasks = new ConcurrentHashMap<>();

    public WebSocketEventListener(PlayerRepository playerRepository,
                                  GameService gameService,
                                  @Qualifier("gameTimerTaskScheduler") ThreadPoolTaskScheduler gameTimerTaskScheduler) {
        this.playerRepository = playerRepository;
        this.gameService = gameService;
        this.gameTimerTaskScheduler = gameTimerTaskScheduler;
    }

    @EventListener
    public void handleSessionConnected(SessionConnectEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        Object playerIdAttr = accessor.getSessionAttributes() != null
                ? accessor.getSessionAttributes().get("playerId")
                : null;
        if (playerIdAttr == null) {
            return;
        }
        String playerId = playerIdAttr.toString();

        playerRepository.setConnected(playerId, true);
        cancelPendingDisconnect(playerId);
        log.debug("WebSocket connected for player {}", playerId);
    }

    @EventListener
    public void handleSessionDisconnect(SessionDisconnectEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        Object playerIdAttr = accessor.getSessionAttributes() != null
                ? accessor.getSessionAttributes().get("playerId")
                : null;
        if (playerIdAttr == null) {
            return;
        }
        String playerId = playerIdAttr.toString();

        playerRepository.setConnected(playerId, false);

        Player player = playerRepository.findById(playerId).orElse(null);
        if (player == null) {
            return;
        }

        String gameId = player.getCurrentGameId();
        if (gameId == null) {
            return;
        }

        scheduleAbandonTask(playerId, gameId);
    }

    public void cancelPendingDisconnect(String playerId) {
        ScheduledFuture<?> future = disconnectTasks.remove(playerId);
        if (future != null) {
            future.cancel(false);
        }
    }

    private void scheduleAbandonTask(String playerId, String gameId) {
        // Replace any existing task for this player
        ScheduledFuture<?> existing = disconnectTasks.remove(playerId);
        if (existing != null) {
            existing.cancel(false);
        }

        Runnable task = () -> {
            try {
                Player latest = playerRepository.findById(playerId).orElse(null);
                if (latest == null) {
                    return;
                }

                if (latest.isConnected()) {
                    return;
                }

                String currentGameId = latest.getCurrentGameId();
                if (currentGameId == null || !currentGameId.equals(gameId)) {
                    return;
                }

                log.info("Ending game {} as abandoned by player {}", gameId, playerId);
                gameService.endGameAbandoned(gameId, playerId);
            } finally {
                disconnectTasks.remove(playerId);
            }
        };

        ScheduledFuture<?> future = gameTimerTaskScheduler.schedule(task, Instant.now().plusSeconds(30));
        disconnectTasks.put(playerId, future);
    }
}

