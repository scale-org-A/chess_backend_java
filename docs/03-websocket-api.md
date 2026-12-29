# WebSocket / STOMP API

This backend uses **STOMP over SockJS**.

## Connection

### Endpoint

- SockJS endpoint: `/ws` (SockJS uses subpaths under `/ws/**`)

### Authentication (required)

Handshake is rejected unless a valid JWT is provided using one of:

- Query param: `?token=<jwt>`
- Header: `Authorization: Bearer <jwt>`

Notes:

- Although HTTP security permits `/ws/**`, the handshake interceptor enforces JWT.
- Session attributes set on handshake: `playerId`, `username`. These are used for move authorization and error routing.

## Broker configuration

- Client send prefix: `/app`
- Subscriptions: `/topic`, `/queue`
- User destination prefix: `/user` (configured, not actively used by current code)

## Client → server (send destinations)

### `/app/game/{gameId}/move`

Payload: `Move`

```json
{
  "from": "e2",
  "to": "e4",
  "promotion": null
}
```

Server behavior:

- Uses `playerId` from the WebSocket session (not from payload) to authorize the move.
- Validates legality using chesslib.
- Updates game state, clocks, move history.
- Broadcasts updated state to `/topic/game/{gameId}` (via Redis pub/sub).

### `/app/game/{gameId}/ping`

Payload: none required.

Purpose:

- Cancels any pending “abandonment” task scheduled on disconnect for this player.

### `/app/game/{gameId}/draw-offer`

Currently a stub (no-op).

## Server → client (subscribe topics)

### `/topic/game/{gameId}`

Payload: `GameUpdateMessage`

```json
{
  "fen": "fen-string",
  "activeColor": "white",
  "whiteMs": 300000,
  "blackMs": 300000,
  "lastUpdated": 1710000000000,
  "status": "IN_PROGRESS",
  "gameOver": false,
  "winner": null,
  "lastMove": {
    "from": "e2",
    "to": "e4",
    "promotion": null
  }
}
```

Notes:

- `winner` is `"white"` | `"black"` | `null` (draw uses `null` in current implementation).
- `gameOver` is derived from `status == FINISHED`.

### `/topic/player/{playerId}/errors`

Payload shape:

```json
{
  "timestamp": 1710000000000,
  "type": "GAME_ERROR",
  "error": "Human readable message",
  "errorType": "InvalidMoveException"
}
```

When emitted:

- Illegal move, not your turn, game not found, illegal state, etc.

### `/topic/player/{playerId}/notifications`

There is a helper in `BroadcastService` to send notifications, but there is no current call site in this codebase.

## Scaling notes (multi-instance)

Game broadcasts are published to Redis channel `chess:game-events` and then forwarded to STOMP topics by each instance. This ensures that:

- Any instance can handle a move and publish the update.
- Clients connected to any instance still receive updates.

