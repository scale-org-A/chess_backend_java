package com.chess.controller;

import com.chess.model.GameState;
import com.chess.model.GameStateResponse;
import com.chess.service.GameHistoryService;
import com.chess.service.GameService;
import jakarta.validation.constraints.Min;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping({"/api/game", "/api/games"})
public class GameRestController {

    private static final long DEFAULT_TIME_CONTROL_MS = 300_000L; // 5 minutes

    private final GameService gameService;
    private final GameHistoryService gameHistoryService;

    public GameRestController(GameService gameService, GameHistoryService gameHistoryService) {
        this.gameService = gameService;
        this.gameHistoryService = gameHistoryService;
    }

    @PostMapping("/create")
    public ResponseEntity<GameStateResponse> createGame(@RequestBody(required = false) CreateGameRequest request) {
        String playerId = currentPlayerId();
        long timeControlMs = request != null && request.getTimeControlMs() != null
                ? request.getTimeControlMs()
                : DEFAULT_TIME_CONTROL_MS;

        GameState state = gameService.createGame(playerId, timeControlMs);
        return ResponseEntity.ok(GameStateResponse.from(state));
    }

    @PostMapping("/{gameId}/join")
    public ResponseEntity<GameStateResponse> joinGame(@PathVariable("gameId") String gameId) {
        String playerId = currentPlayerId();
        GameState state = gameService.joinGame(gameId, playerId);
        return ResponseEntity.ok(GameStateResponse.from(state));
    }

    @GetMapping("/{gameId}")
    public ResponseEntity<GameStateResponse> getGame(@PathVariable("gameId") String gameId) {
        Optional<GameState> state = gameService.getGame(gameId);
        return state.map(s -> ResponseEntity.ok(GameStateResponse.from(s)))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/{gameId}/resign")
    public ResponseEntity<Void> resign(@PathVariable("gameId") String gameId) {
        String playerId = currentPlayerId();
        gameService.resign(gameId, playerId);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{gameId}/history")
    public ResponseEntity<GameReplayResponse> getGameHistory(
            @PathVariable("gameId") String gameId) {

        String requestingUserId = currentPlayerId();

        var historyOpt = gameHistoryService.getLatestHistoryForGame(gameId);
        if (historyOpt.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Game history not found");
        }

        var history = historyOpt.get();

        // Authorization: only participants can view the replay
        if (!requestingUserId.equals(history.getWhitePlayer().getId().toString()) &&
                !requestingUserId.equals(history.getBlackPlayer().getId().toString())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not a participant in this game");
        }

        List<GameHistoryService.MoveResponse> moves = gameHistoryService.parseMoves(history.getMoveHistoryJson());

        GameReplayResponse resp = new GameReplayResponse();
        // Frontend treats null as \"standard starting position\".
        resp.setStartingFen(null);
        resp.setMoves(moves);

        return ResponseEntity.ok(resp);
    }

    private String currentPlayerId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getPrincipal() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unauthenticated request");
        }
        return auth.getPrincipal().toString();
    }

    public static class CreateGameRequest {
        @Min(10_000)
        private Long timeControlMs;

        public Long getTimeControlMs() {
            return timeControlMs;
        }

        public void setTimeControlMs(Long timeControlMs) {
            this.timeControlMs = timeControlMs;
        }
    }

    public static class GameReplayResponse {
        private String startingFen;
        private List<GameHistoryService.MoveResponse> moves;

        public String getStartingFen() {
            return startingFen;
        }

        public void setStartingFen(String startingFen) {
            this.startingFen = startingFen;
        }

        public List<GameHistoryService.MoveResponse> getMoves() {
            return moves;
        }

        public void setMoves(List<GameHistoryService.MoveResponse> moves) {
            this.moves = moves;
        }
    }
}


