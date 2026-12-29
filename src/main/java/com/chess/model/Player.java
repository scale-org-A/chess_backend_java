package com.chess.model;

public class Player {

    private String playerId;
    private String username;
    private String currentGameId;
    private boolean connected;

    public Player() {
    }

    public Player(String playerId, String username, String currentGameId, boolean connected) {
        this.playerId = playerId;
        this.username = username;
        this.currentGameId = currentGameId;
        this.connected = connected;
    }

    public String getPlayerId() {
        return playerId;
    }

    public void setPlayerId(String playerId) {
        this.playerId = playerId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getCurrentGameId() {
        return currentGameId;
    }

    public void setCurrentGameId(String currentGameId) {
        this.currentGameId = currentGameId;
    }

    public boolean isConnected() {
        return connected;
    }

    public void setConnected(boolean connected) {
        this.connected = connected;
    }
}

