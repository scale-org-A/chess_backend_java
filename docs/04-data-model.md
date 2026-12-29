# Data Model

This backend uses:

- **Redis** for live game state + player connection/mapping
- **PostgreSQL** for users + completed game history

## Redis

### Live game state

#### Key: `game:{gameId}` (HASH)

Written by: `GameRepository.save(GameState)`

Fields:

- `gameId` (string)
- `fen` (string)
- `whitePlayerId` (string)
- `blackPlayerId` (string or absent/null)
- `activeColor` (string: `"white"` | `"black"`)
- `whiteMs` (string long)
- `blackMs` (string long)
- `turnStartedAt` (string long, epoch ms)
- `status` (string enum: `WAITING` | `IN_PROGRESS` | `FINISHED`)
- `result` (string enum: `WHITE_WIN` | `BLACK_WIN` | `DRAW`) (only when finished)
- `timeControlMs` (string long)
- `moveHistory` (string): comma-separated LAN moves, e.g. `e2e4,e7e5,g1f3`

TTL behavior:

- When `status == FINISHED`: Redis key expires after **2 hours**
- Otherwise: key is persisted (no TTL)

#### Key: `games:active` (SET)

Maintained by: `GameRepository.save(GameState)`

- Contains gameIds for games with `status == IN_PROGRESS`
- Used by the scheduler to sweep active games for timeouts

### Players

#### Key: `player:{playerId}` (HASH)

Written by: `PlayerRepository.save(Player)` and updates.

Fields:

- `playerId` (string UUID)
- `username` (string)
- `currentGameId` (string, optional)
- `connected` (`"true"` | `"false"`)

#### Key: `player:username:{lower(username)}` (STRING)

Maintained by: `PlayerRepository.save(Player)`

- Value is `playerId`
- Enables lookup by username

## PostgreSQL (JPA)

### Table: `users`

Entity: `com.chess.entity.User`

Columns:

- `id` UUID (PK)
- `username` varchar(100) unique not null
- `password_hash` varchar(200) not null (bcrypt)
- `created_at` timestamp not null

### Table: `game_history`

Entity: `com.chess.entity.GameHistory`

Columns:

- `id` UUID (PK)
- `white_player_id` UUID FK → `users.id` (not null)
- `black_player_id` UUID FK → `users.id` (not null)
- `winner` enum string: `WHITE` | `BLACK` | `DRAW`
- `reason` enum string: `CHECKMATE` | `TIMEOUT` | `RESIGNATION` | `STALEMATE` | `DRAW`
- `move_history` TEXT (JSON array string of LAN moves like `["e2e4","e7e5"]`)
- `game_id` string (Redis game id)
- `time_control_ms` bigint
- `started_at` timestamp
- `ended_at` timestamp

## Game lifecycle (state machine)

### Status

- `WAITING`: created; only White assigned; not in `games:active`
- `IN_PROGRESS`: both players assigned; in `games:active`; clocks running; moves allowed
- `FINISHED`: game ended by checkmate/draw/resign/timeout/abandon; removed from `games:active`; game hash TTL 2 hours

### End reasons

End-of-game persistence is done by `GameHistoryService.recordHistory(GameState, reason)` for:

- `CHECKMATE` (from `GameService.processMove`)
- `DRAW` (from `GameService.processMove` when `board.isStaleMate()` or `board.isDraw()`)
- `RESIGNATION` (from `GameService.resign` and `GameService.endGameAbandoned`)
- `TIMEOUT` (from `TimerService.checkTimeout`)

