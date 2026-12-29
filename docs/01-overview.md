# Backend Overview

## What this service does

This backend provides:

- **Authentication** (register/login) via JWT
- **User profile + completed game history** from PostgreSQL
- **Live chess games** stored in Redis (FEN + timers + move list)
- **Real-time gameplay** over WebSocket (STOMP/SockJS)
- **Server-authoritative move validation** using chesslib
- **Clock handling** with a scheduler (timeouts) + disconnect abandonment policy

## Tech stack

- **Java**: 21
- **Spring Boot**: 3.3.x
- **WebSockets**: STOMP over SockJS
- **Redis**: live game state + pub/sub fanout across app instances
- **PostgreSQL**: users + completed games (`game_history`)
- **JWT (HS256)**: REST auth + WebSocket handshake auth
- **Chess rules**: `com.github.bhlangonijr:chesslib`

## High-level architecture

### Storage split

- **Redis** (authoritative live state): `GameState` is stored as a Redis hash per game (`game:{gameId}`).
- **Postgres** (historical): completed games are persisted to `game_history` for the “my history” list and replay endpoint.

### Real-time fanout

After any state mutation (move/resign/timeout/abandon):

1. The app builds a `GameUpdateMessage`.
2. `BroadcastService` publishes it to Redis channel `chess:game-events`.
3. All app instances consume that channel (`GameEventListener`) and forward to STOMP topic `/topic/game/{gameId}`.

This allows horizontal scaling: any instance can process a move; all instances can broadcast the result to connected clients.

### Concurrency model

All mutating operations for a given gameId are serialized via a per-game `ReentrantLock` (see `GameLockManager`), used by:

- `GameService.joinGame`
- `GameService.processMove`
- `GameService.resign`
- `GameService.endGameAbandoned`
- `TimerService.checkTimeout`

## Core domain models (runtime)

### Live game state (`GameState`, Redis)

Fields (conceptually):

- `gameId`
- `fen` (authoritative board state)
- `whitePlayerId`, `blackPlayerId`
- `activeColor` (`"white"` | `"black"`)
- `whiteMs`, `blackMs` (remaining time)
- `turnStartedAt` (epoch ms)
- `status` (`WAITING` | `IN_PROGRESS` | `FINISHED`)
- `result` (`WHITE_WIN` | `BLACK_WIN` | `DRAW` | null)
- `moveHistory` (LAN strings like `e2e4`, `a7a8q`)
- `timeControlMs`

### Client DTOs

- `GameStateResponse`: REST `GET /api/game/{gameId}` response; includes `lastUpdated` (mapped from `turnStartedAt`).
- `Move`: `{ from: "e2", to: "e4", promotion?: "q"|"r"|"b"|"n" }`
- `GameUpdateMessage`: WebSocket broadcast payload: FEN, clocks, status, `lastMove`, etc.

## Key flows

### Register / login

- REST: `POST /api/auth/register` or `POST /api/auth/login`
- Creates/ensures:
  - `users` row in Postgres (credentials)
  - `player:{playerId}` hash in Redis (connection + current game mapping)
- Returns JWT token.

### Create game

- REST: `POST /api/game/create`
- Creates a new `GameState` in Redis with:
  - `whitePlayerId = creator`
  - `blackPlayerId = null`
  - `status = WAITING`
- Sets Redis player mapping: `player:{id}.currentGameId = gameId`.

### Join game

- REST: `POST /api/game/{gameId}/join`
- Under game lock:
  - sets `blackPlayerId`, `status = IN_PROGRESS`, `activeColor = white`, `turnStartedAt = now`
  - sets both players’ `currentGameId` in Redis

### Move

- WebSocket: client sends to `/app/game/{gameId}/move` with `Move`
- Server:
  - validates correct turn + legal move using chesslib
  - applies move, updates timers, updates FEN, updates history list
  - broadcasts update to `/topic/game/{gameId}` (via Redis pubsub)
  - persists to `game_history` if game ended (mate/draw)

### Resign

- REST: `POST /api/game/{gameId}/resign`
- Ends game, broadcasts final state, records history.

### Timeout

- Scheduler every 500ms checks active games (from Redis set `games:active`)
- If active player’s clock expired:
  - ends game, broadcasts, records history

### Disconnect abandonment

- On STOMP disconnect: backend sets `player.connected=false` and schedules a 30s grace timer.
- If still disconnected after 30s and still in the same game: game ends via `endGameAbandoned`.
- Client can cancel this via reconnect (connect event) or `/app/game/{gameId}/ping`.

## Source layout (important packages)

- `com.chess.controller` — REST + WebSocket controllers
- `com.chess.service` — game logic, auth, timers, broadcast, history
- `com.chess.repository` — Redis repositories (live) + JPA repos (persistent)
- `com.chess.websocket` — handshake auth + connect/disconnect + Redis pubsub listener
- `com.chess.config` — Spring configs (security, ws broker, redis listener, scheduler)
- `com.chess.entity` — JPA entities
- `com.chess.model` — runtime models + DTOs

