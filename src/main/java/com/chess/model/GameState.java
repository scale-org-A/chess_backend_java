package com.chess.model;

import java.util.ArrayList;
import java.util.List;

public class GameState {

    private String gameId;

    private String fen;

    private String whitePlayerId;
    private String blackPlayerId;

    /**
     * "white" or "black".
     */
    private String activeColor;

    /**
     * Remaining time in milliseconds.
     */
    private long whiteMs;
    private long blackMs;

    /**
     * Epoch millis when the current turn started.
     */
    private long turnStartedAt;

    private GameStatus status;
    private GameResult result;

    /**
     * Simple LAN notation list, e.g. "e2e4", "e7e5".
     */
    private List<String> moveHistory = new ArrayList<>();

    /**
     * Initial time control per player in milliseconds.
     */
    private long timeControlMs;

    public GameState() {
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

