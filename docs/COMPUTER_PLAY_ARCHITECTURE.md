# Computer Play Mode (Human vs Computer) — Architecture

This document explains how to add a **computer opponent** in a way that fits the current backend architecture (Redis live state + WebSocket moves + Redis pub/sub broadcast) and scales cleanly.

## Goals

- **Reuse existing rules/validation**: engine moves must go through `GameService.processMove(...)`.
- **No new real-time transport**: clients keep using `/app/game/{gameId}/move` and subscribing to `/topic/game/{gameId}`.
- **Scalable execution**: engine “thinking” runs asynchronously with a bounded worker pool.

## Proposed design

### Represent the engine as a virtual player

- Add a constant: `ENGINE_PLAYER_ID = "__engine__"` (or similar).
- Add a game discriminator in `GameState`:
  - `gameType`: `HUMAN_VS_HUMAN` | `HUMAN_VS_ENGINE`
  - optional `engineSide`: `"white"` | `"black"` (or derive by checking which playerId equals `ENGINE_PLAYER_ID`)

For vs-engine games:

- Human plays white: `whitePlayerId = humanId`, `blackPlayerId = ENGINE_PLAYER_ID`
- Human plays black: `whitePlayerId = ENGINE_PLAYER_ID`, `blackPlayerId = humanId`

### Trigger engine moves asynchronously

After any successful move (or after creation if engine starts), if:

- `state.status == IN_PROGRESS`
- `state.gameType == HUMAN_VS_ENGINE`
- `state.activeColor` belongs to the engine side

