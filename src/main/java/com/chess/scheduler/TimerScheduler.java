package com.chess.scheduler;

import java.util.List;
import java.util.Set;

import com.chess.model.GameState;
import com.chess.repository.GameRepository;
import com.chess.service.TimerService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class TimerScheduler {

    private final GameRepository gameRepository;
    private final TimerService timerService;

    public TimerScheduler(GameRepository gameRepository, TimerService timerService) {
        this.gameRepository = gameRepository;
        this.timerService = timerService;
    }

    /**
     * Periodically check all active games for timeouts.
     */
    @Scheduled(fixedRate = 500, initialDelay = 500, scheduler = "gameTimerTaskScheduler")
    public void checkAllTimers() {
        Set<String> gameIds = gameRepository.getActiveGameIds();
        if (gameIds.isEmpty()) {
            return;
        }

        List<GameState> states = gameRepository.batchLoad(gameIds);
        for (GameState state : states) {
            timerService.checkTimeout(state);
        }
    }
}

