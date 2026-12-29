package com.chess.model;

import java.util.ArrayList;
import java.util.List;

/**
 * DTO returned to clients for game state.
 * Mirrors {@link GameState} but adds a flat {@code lastUpdated} field
 * which is mapped from {@code turnStartedAt} and used by the frontend
 * for smooth timer calculations.
 */
public class GameStateResponse {

    private String gameId;
    private String fen;
    private String whitePlayerId;
    private String blackPlayerId;
    private String activeColor;
    private long whiteMs;
    private long blackMs;
    private long turnStartedAt;
    private long lastUpdated;
    private GameStatus status;
    private GameResult result;
    private List<String> moveHistory = new ArrayList<>();
    private long timeControlMs;

    public static GameStateResponse from(GameState state) {
        GameStateResponse resp = new GameStateResponse();
        if (state == null) {
            return resp;
        }
        resp.setGameId(state.getGameId());
        resp.setFen(state.getFen());
        resp.setWhitePlayerId(state.getWhitePlayerId());
        resp.setBlackPlayerId(state.getBlackPlayerId());
        resp.setActiveColor(state.getActiveColor());
        resp.setWhiteMs(state.getWhiteMs());
        resp.setBlackMs(state.getBlackMs());
        resp.setTurnStartedAt(state.getTurnStartedAt());
        // lastUpdated is defined as the start time of the current turn
        resp.setLastUpdated(state.getTurnStartedAt());
        resp.setStatus(state.getStatus());
        resp.setResult(state.getResult());
        if (state.getMoveHistory() != null) {
            resp.setMoveHistory(new ArrayList<>(state.getMoveHistory()));
        }
        resp.setTimeControlMs(state.getTimeControlMs());
        return resp;
    }

    public String getGameId() {
        return gameId;
    }

    public void setGameId(String gameId) {
        this.gameId = gameId;
    }

    public String getFen() {
        return fen;
    }

    public void setFen(String fen) {
        this.fen = fen;
    }

    public String getWhitePlayerId() {
        return whitePlayerId;
    }

    public void setWhitePlayerId(String whitePlayerId) {
        this.whitePlayerId = whitePlayerId;
    }

    public String getBlackPlayerId() {
        return blackPlayerId;
    }

    public void setBlackPlayerId(String blackPlayerId) {
        this.blackPlayerId = blackPlayerId;
    }

    public String getActiveColor() {
        return activeColor;
    }

    public void setActiveColor(String activeColor) {
        this.activeColor = activeColor;
    }

    public long getWhiteMs() {
        return whiteMs;
    }

    public void setWhiteMs(long whiteMs) {
        this.whiteMs = whiteMs;
    }

    public long getBlackMs() {
        return blackMs;
    }

    public void setBlackMs(long blackMs) {
        this.blackMs = blackMs;
    }

    public long getTurnStartedAt() {
        return turnStartedAt;
    }

    public void setTurnStartedAt(long turnStartedAt) {
        this.turnStartedAt = turnStartedAt;
    }

    public long getLastUpdated() {
        return lastUpdated;
    }

    public void setLastUpdated(long lastUpdated) {
        this.lastUpdated = lastUpdated;
    }

    public GameStatus getStatus() {
        return status;
    }

    public void setStatus(GameStatus status) {
        this.status = status;
    }

    public GameResult getResult() {
        return result;
    }

    public void setResult(GameResult result) {
        this.result = result;
    }

    public List<String> getMoveHistory() {
        return moveHistory;
    }

    public void setMoveHistory(List<String> moveHistory) {
        this.moveHistory = moveHistory;
    }

    public long getTimeControlMs() {
        return timeControlMs;
    }

    public void setTimeControlMs(long timeControlMs) {
        this.timeControlMs = timeControlMs;
    }
}

