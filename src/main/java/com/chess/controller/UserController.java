package com.chess.controller;

import com.chess.entity.GameHistory;
import com.chess.entity.User;
import com.chess.repository.GameHistoryRepository;
import com.chess.repository.UserRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserRepository userRepository;
    private final GameHistoryRepository gameHistoryRepository;
    private final ObjectMapper objectMapper;

    public UserController(UserRepository userRepository,
                          GameHistoryRepository gameHistoryRepository,
                          ObjectMapper objectMapper) {
        this.userRepository = userRepository;
        this.gameHistoryRepository = gameHistoryRepository;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> getMe() {
        User user = currentUser();
        UserProfileResponse resp = new UserProfileResponse();
        resp.setId(user.getId().toString());
        resp.setUsername(user.getUsername());
        resp.setCreatedAt(user.getCreatedAt());
        return ResponseEntity.ok(resp);
    }

    @GetMapping("/me/history")
    public ResponseEntity<GameHistoryPageResponse> getMyHistory(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {

        User user = currentUser();
        if (page < 0) {
            page = 0;
        }
        if (size <= 0 || size > 100) {
            size = 20;
        }
        Pageable pageable = PageRequest.of(page, size);

        Page<GameHistory> histories = gameHistoryRepository
                .findByWhitePlayerOrBlackPlayerOrderByStartedAtDesc(user, user, pageable);

        List<GameHistoryItemResponse> items = histories.getContent().stream()
                .map(h -> toHistoryItem(h, user))
                .toList();

        GameHistoryPageResponse resp = new GameHistoryPageResponse();
        resp.setItems(items);
        resp.setPage(histories.getNumber());
        resp.setSize(histories.getSize());
        resp.setTotalItems(histories.getTotalElements());
        resp.setTotalPages(histories.getTotalPages());

        return ResponseEntity.ok(resp);
    }

    private User currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getPrincipal() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unauthenticated request");
        }
        String id = auth.getPrincipal().toString();
        try {
            UUID uuid = UUID.fromString(id);
            return userRepository.findById(uuid)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid user id");
        }
    }

    private GameHistoryItemResponse toHistoryItem(GameHistory h, User currentUser) {
        GameHistoryItemResponse item = new GameHistoryItemResponse();
        // Prefer gameId for new records; fall back to row id for older ones.
        String gameIdOrRowId = h.getGameId() != null ? h.getGameId() : h.getId().toString();
        item.setId(gameIdOrRowId);
        item.setWhitePlayerUsername(h.getWhitePlayer().getUsername());
        item.setBlackPlayerUsername(h.getBlackPlayer().getUsername());
        item.setYouAre(
                currentUser.getId().equals(h.getWhitePlayer().getId()) ? "white" :
                        currentUser.getId().equals(h.getBlackPlayer().getId()) ? "black" : null
        );
        item.setWinner(switch (h.getWinner()) {
            case WHITE -> "white";
            case BLACK -> "black";
            case DRAW -> "draw";
        });
        item.setReason(h.getReason().name());
        item.setTimeControlMs(h.getTimeControlMs());
        item.setStartedAt(h.getStartedAt());
        item.setEndedAt(h.getEndedAt());
        item.setMoveCount(extractMoveCount(h.getMoveHistoryJson()));
        return item;
    }

    private int extractMoveCount(String moveHistoryJson) {
        if (moveHistoryJson == null || moveHistoryJson.isEmpty()) {
            return 0;
        }
        try {
            List<String> moves = objectMapper.readValue(
                    moveHistoryJson, new TypeReference<List<String>>() {});
            return moves != null ? moves.size() : 0;
        } catch (Exception ex) {
            return 0;
        }
    }

    public static class UserProfileResponse {
        private String id;
        private String username;
        private Instant createdAt;

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public Instant getCreatedAt() {
            return createdAt;
        }

        public void setCreatedAt(Instant createdAt) {
            this.createdAt = createdAt;
        }
    }

    public static class GameHistoryItemResponse {
        private String id;
        private String whitePlayerUsername;
        private String blackPlayerUsername;
        private String youAre;      // "white" | "black" | null
        private String winner;      // "white" | "black" | "draw"
        private String reason;      // CHECKMATE / TIMEOUT / RESIGNATION / STALEMATE / DRAW
        private long timeControlMs;
        private Instant startedAt;
        private Instant endedAt;
        private int moveCount;

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public String getWhitePlayerUsername() {
            return whitePlayerUsername;
        }

        public void setWhitePlayerUsername(String whitePlayerUsername) {
            this.whitePlayerUsername = whitePlayerUsername;
        }

        public String getBlackPlayerUsername() {
            return blackPlayerUsername;
        }

        public void setBlackPlayerUsername(String blackPlayerUsername) {
            this.blackPlayerUsername = blackPlayerUsername;
        }

        public String getYouAre() {
            return youAre;
        }

        public void setYouAre(String youAre) {
            this.youAre = youAre;
        }

        public String getWinner() {
            return winner;
        }

        public void setWinner(String winner) {
            this.winner = winner;
        }

        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }

        public long getTimeControlMs() {
            return timeControlMs;
        }

        public void setTimeControlMs(long timeControlMs) {
            this.timeControlMs = timeControlMs;
        }

        public Instant getStartedAt() {
            return startedAt;
        }

        public void setStartedAt(Instant startedAt) {
            this.startedAt = startedAt;
        }

        public Instant getEndedAt() {
            return endedAt;
        }

        public void setEndedAt(Instant endedAt) {
            this.endedAt = endedAt;
        }

        public int getMoveCount() {
            return moveCount;
        }

        public void setMoveCount(int moveCount) {
            this.moveCount = moveCount;
        }
    }

    public static class GameHistoryPageResponse {
        private List<GameHistoryItemResponse> items = Collections.emptyList();
        private int page;
        private int size;
        private long totalItems;
        private int totalPages;

        public List<GameHistoryItemResponse> getItems() {
            return items;
        }

        public void setItems(List<GameHistoryItemResponse> items) {
            this.items = items;
        }

        public int getPage() {
            return page;
        }

        public void setPage(int page) {
            this.page = page;
        }

        public int getSize() {
            return size;
        }

        public void setSize(int size) {
            this.size = size;
        }

        public long getTotalItems() {
            return totalItems;
        }

        public void setTotalItems(long totalItems) {
            this.totalItems = totalItems;
        }

        public int getTotalPages() {
            return totalPages;
        }

        public void setTotalPages(int totalPages) {
            this.totalPages = totalPages;
        }
    }
}

