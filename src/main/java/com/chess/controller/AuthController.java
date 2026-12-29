package com.chess.controller;

import java.util.UUID;

import com.chess.entity.User;
import com.chess.model.Player;
import com.chess.repository.PlayerRepository;
import com.chess.repository.UserRepository;
import com.chess.service.AuthService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository userRepository;
    private final PlayerRepository playerRepository;
    private final AuthService authService;
    private final PasswordEncoder passwordEncoder;

    public AuthController(UserRepository userRepository,
                          PlayerRepository playerRepository,
                          AuthService authService,
                          PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.playerRepository = playerRepository;
        this.authService = authService;
        this.passwordEncoder = passwordEncoder;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody AuthRequest request) {
        userRepository.findByUsername(request.getUsername())
                .ifPresent(existing -> {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already taken");
                });

        String passwordHash = passwordEncoder.encode(request.getPassword());

        User user = new User();
        user.setUsername(request.getUsername());
        user.setPasswordHash(passwordHash);
        user = userRepository.save(user);

        String playerId = user.getId().toString();

        // Keep lightweight Player record in Redis for connection / game mapping
        Player player = new Player();
        player.setPlayerId(playerId);
        player.setUsername(request.getUsername());
        player.setConnected(false);
        playerRepository.save(player);

        String token = authService.generateToken(playerId, request.getUsername());

        AuthResponse response = new AuthResponse();
        response.setPlayerId(playerId);
        response.setUsername(request.getUsername());
        response.setToken(token);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody AuthRequest request) {
        User user = userRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }

        String playerId = user.getId().toString();

        // Ensure Player cache entry exists for this user
        Player player = new Player();
        player.setPlayerId(playerId);
        player.setUsername(user.getUsername());
        player.setConnected(false);
        playerRepository.save(player);

        String token = authService.generateToken(playerId, user.getUsername());

        AuthResponse response = new AuthResponse();
        response.setPlayerId(playerId);
        response.setUsername(user.getUsername());
        response.setToken(token);
        return ResponseEntity.ok(response);
    }

    public static class AuthRequest {
        @NotBlank
        private String username;
        @NotBlank
        private String password;

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }
    }

    public static class AuthResponse {
        private String playerId;
        private String username;
        private String token;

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

        public String getToken() {
            return token;
        }

        public void setToken(String token) {
            this.token = token;
        }
    }
}

