package com.chess.service;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

import org.springframework.stereotype.Component;

@Component
public class GameLockManager {

    private final ConcurrentHashMap<String, ReentrantLock> gameLocks = new ConcurrentHashMap<>();

    public ReentrantLock lockForGame(String gameId) {
        return gameLocks.computeIfAbsent(gameId, id -> new ReentrantLock());
    }
}

