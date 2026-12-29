# Ops / Runbook

## Build & run

### Build (jar)

```bash
mvn -DskipTests package
```

Output:

- `target/chess-backend-0.0.1-SNAPSHOT.jar`

### Run (dev profile)

Dev is the default profile (`spring.profiles.active: dev` in `application.yml`).

```bash
mvn spring-boot:run
```

### Run (prod profile)

```bash
SPRING_PROFILES_ACTIVE=prod java -jar target/chess-backend-0.0.1-SNAPSHOT.jar
```

### Docker / Compose

```bash
docker compose up --build
```

Compose brings up:

- Redis (AOF enabled)
- Postgres 16
- App (Spring profile `prod`)

## Configuration

### Profiles

- `application.yml`: base defaults (and sets `dev` as active)
- `application-dev.yml`: dev DB + dev redis + JPA ddl-auto update
- `application-prod.yml`: environment-variable driven config

### Environment variables (prod)

From `application-prod.yml` / docker-compose:

- **`PORT`** (default `8080`)
- **`REDIS_HOST`** (default `localhost`)
- **`REDIS_PORT`** (default `6379`)
- **`REDIS_DB`** (default `0`)
- **`DB_HOST`** (default `db`)
- **`DB_PORT`** (default `5432`)
- **`DB_NAME`** (default `chess`)
- **`DB_USER`** (default `chess`)
- **`DB_PASSWORD`** (default `chess`)
- **`CHESS_JWT_SECRET`** (**required**)

#### JWT secret requirements

The code uses JJWT `Keys.hmacShaKeyFor(...)` with HS256. This requires a sufficiently long secret; use a long random string (32+ bytes is a good practical baseline).

## Ports

- HTTP/WebSocket: `8080` by default
- Postgres: `5432` (compose maps host 5432)
- Redis: `6379` (compose uses default internal port)

## Operational behavior

### Real-time scale-out (multi-instance)

State broadcasts are published to Redis pub/sub channel:

- `chess:game-events`

Every instance listens to this channel and forwards updates to STOMP `/topic/game/{gameId}`. This supports horizontal scaling with sticky or non-sticky load balancing (clients can be connected to any instance).

### Game clocks (timeout)

- Scheduler runs every **500ms** (`TimerScheduler`) using a `ThreadPoolTaskScheduler` bean (`poolSize=4`).
- Active game IDs are read from Redis set `games:active`.
- Each active game is checked for timeout; if timed out, the game ends and history is written.

### Disconnect abandonment

On WebSocket disconnect:

- player is marked `connected=false` in Redis
- if they are in a game (`currentGameId`), a timer is scheduled for **30s**
- if still disconnected and still in same game after 30s → game ends as abandoned (`endGameAbandoned`)

On reconnect:

- player is marked connected
- pending abandonment task is cancelled

Additionally, client may send `/app/game/{gameId}/ping` to explicitly cancel the pending abandonment.

## Troubleshooting

### “WebSocket connects but moves fail”

Common causes:

- Missing/invalid JWT in handshake (`?token=` or `Authorization: Bearer`)
- Client subscribed to wrong topic (must be `/topic/game/{gameId}`)
- Sending to wrong destination (must be `/app/game/{gameId}/move`)

### “Game timers look wrong”

Notes:

- REST `GameStateResponse.lastUpdated` is set to `turnStartedAt` (start time of current turn).
- WebSocket `GameUpdateMessage.lastUpdated` is set to “now” when broadcast happens.

### “History endpoint returns 404”

`GET /api/game/{gameId}/history` is backed by Postgres `game_history`. If the game hasn’t finished (or history write failed), this endpoint will return 404.

