# REST API

Base URL examples assume `http://localhost:8080`.

## Authentication

JWT is required for most endpoints. Send:

- `Authorization: Bearer <token>`

### POST `/api/auth/register`

Create a new user and return a JWT.

**Request**

```json
{
  "username": "alice",
  "password": "password123"
}
```

**Responses**

- `200 OK`

```json
{
  "playerId": "uuid-string",
  "username": "alice",
  "token": "jwt"
}
```

- `409 CONFLICT` if username taken.

### POST `/api/auth/login`

Login and return a JWT.

**Request**

```json
{
  "username": "alice",
  "password": "password123"
}
```

**Responses**

- `200 OK` same as register response
- `401 UNAUTHORIZED` for invalid credentials

## Users

### GET `/api/users/me` (auth required)

**Response**

```json
{
  "id": "uuid-string",
  "username": "alice",
  "createdAt": "2026-03-08T12:34:56.000Z"
}
```

### GET `/api/users/me/history` (auth required)

Query:

- `page` (default `0`)
- `size` (default `20`, max `100`)

**Response**

```json
{
  "items": [
    {
      "id": "gameId-or-rowId",
      "whitePlayerUsername": "alice",
      "blackPlayerUsername": "bob",
      "youAre": "white",
      "winner": "white",
      "reason": "CHECKMATE",
      "timeControlMs": 300000,
      "startedAt": "2026-03-08T12:00:00.000Z",
      "endedAt": "2026-03-08T12:07:30.000Z",
      "moveCount": 42
    }
  ],
  "page": 0,
  "size": 20,
  "totalItems": 1,
  "totalPages": 1
}
```

## Games

These endpoints are mapped under **both** `/api/game` and `/api/games`.

### POST `/api/game/create` (auth required)

Create a new game as White.

**Request (optional)**

```json
{
  "timeControlMs": 300000
}
```

Notes:

- If omitted, backend uses `300000` (5 minutes).
- Minimum allowed by validation is `10000`.

**Response**

`GameStateResponse`:

```json
{
  "gameId": "uuid-string",
  "fen": "fen-string",
  "whitePlayerId": "uuid-string",
  "blackPlayerId": null,
  "activeColor": "white",
  "whiteMs": 300000,
  "blackMs": 300000,
  "turnStartedAt": 1710000000000,
  "lastUpdated": 1710000000000,
  "status": "WAITING",
  "result": null,
  "moveHistory": [],
  "timeControlMs": 300000
}
```

### POST `/api/game/{gameId}/join` (auth required)

Join the game as Black.

**Response**: `GameStateResponse` (status becomes `IN_PROGRESS`).

### GET `/api/game/{gameId}` (public)

Fetch current live game state.

Notes:

- Allowed without JWT (reconnection / observers).
- Returns `404` if not found in Redis.

**Response**: `GameStateResponse` (same schema as above).

### POST `/api/game/{gameId}/resign` (auth required)

Resign the current in-progress game.

**Response**

- `200 OK` (empty body)

### GET `/api/game/{gameId}/history` (auth required, participants only)

Return a replay payload built from the latest `game_history` record for that `gameId`.

Authorization:

- Requester must be either `white_player_id` or `black_player_id` in the stored history record.

**Response**

```json
{
  "startingFen": null,
  "moves": [
    { "from": "e2", "to": "e4", "promotion": null },
    { "from": "e7", "to": "e5", "promotion": null }
  ]
}
```

Note:

- `startingFen` is always `null` currently; frontend treats `null` as standard initial position.

## Common error format (REST)

REST errors are normalized to:

```json
{
  "timestamp": 1710000000000,
  "status": 400,
  "error": "Human-readable message"
}
```

