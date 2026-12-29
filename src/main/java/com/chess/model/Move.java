package com.chess.model;

import jakarta.validation.constraints.NotBlank;

public class Move {

    @NotBlank
    private String from; // e.g. "e2"

    @NotBlank
    private String to;   // e.g. "e4"

    /**
     * Optional promotion piece: "q", "r", "b", "n" or null.
     */
    private String promotion;

    public Move() {
    }

    public Move(String from, String to, String promotion) {
        this.from = from;
        this.to = to;
        this.promotion = promotion;
    }

    public String getFrom() {
        return from;
    }

    public void setFrom(String from) {
        this.from = from;
    }

    public String getTo() {
        return to;
    }

    public void setTo(String to) {
        this.to = to;
    }

    public String getPromotion() {
        return promotion;
    }

    public void setPromotion(String promotion) {
        this.promotion = promotion;
    }
}

