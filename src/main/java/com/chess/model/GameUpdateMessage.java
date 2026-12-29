package com.chess.model;

public class GameUpdateMessage {

    private String fen;
    private String activeColor;
    private long whiteMs;
    private long blackMs;
    private long lastUpdated;
    private String status;
    private boolean gameOver;
    private String winner; // "white", "black", or null
    private Move lastMove;

    public GameUpdateMessage() {
    }

    public String getFen() {
        return fen;
    }

    public void setFen(String fen) {
        this.fen = fen;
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

    public long getLastUpdated() {
        return lastUpdated;
    }

    public void setLastUpdated(long lastUpdated) {
        this.lastUpdated = lastUpdated;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public boolean isGameOver() {
        return gameOver;
    }

    public void setGameOver(boolean gameOver) {
        this.gameOver = gameOver;
    }

    public String getWinner() {
        return winner;
    }

    public void setWinner(String winner) {
        this.winner = winner;
    }

    public Move getLastMove() {
        return lastMove;
    }

    public void setLastMove(Move lastMove) {
        this.lastMove = lastMove;
    }
}

