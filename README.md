# ♟️ Chess2Mate - Real-Time Multiplayer Chess Platform

![Java](https://img.shields.io/badge/Java-21-orange.svg)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.3-brightgreen.svg)
![WebSockets](https://img.shields.io/badge/WebSockets-STOMP-blue.svg)
![Redis](https://img.shields.io/badge/Redis-Pub%2FSub-red.svg)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-RDS-blue.svg)
![AWS](https://img.shields.io/badge/AWS-Cloud-FF9900.svg)

**Chess2Mate** is a highly scalable, real-time multiplayer chess platform backend. Built to seamlessly handle thousands of concurrent players, it features robust server-authoritative move validation, a fault-tolerant game clock, and a highly efficient stateful WebSocket architecture synchronized via Redis Pub/Sub.

---

## ✨ Key Achievements & Features

- 🏆 **Real-Time Multiplayer Platform:** Engineered a server-authoritative backend with precise move validation (via `chesslib`) and a highly accurate, fault-tolerant game clock.
- ⚡ **Stateful WebSocket Architecture:** Designed a scalable WebSocket (STOMP/SockJS) architecture utilizing per-game locking for concurrency control and **Redis Pub/Sub** broadcasting for real-time cross-instance state synchronization.
- ☁️ **Enterprise Cloud Deployment:** Deployed on **AWS** using EC2 Auto Scaling (and ECS Fargate) behind an Application Load Balancer (ALB). Leveraged **ElastiCache Redis** for shared, ephemeral game state and **RDS PostgreSQL** for persistent user and match history data.
- 🤖 **High-Performance Analysis:** Integrated **Stockfish** on backend instances for sub-50ms move analysis. The frontend is delivered via **S3 + CloudFront**, collectively supporting **10k+ concurrent users**.

## 🏗️ Architecture & System Design

The application is built ground-up for horizontal scalability. Live game states (clocks, FEN, moves) are stored ephemerally in Redis to ensure extremely low latency, while completed game records and user profiles are persisted to PostgreSQL. 

**AWS Architecture Diagram:**

![Architecture Diagram](docs/chess2mate-deployment-diagram.jpeg)

### Core Technologies
- **Backend:** Java 21, Spring Boot 3.3, Spring Security, JWT (HS256)
- **Real-Time Communication:** WebSockets (STOMP/SockJS)
- **Data & Caching:** Redis (Live State + Pub/Sub Fanout), PostgreSQL (Persistent Data)
- **Cloud Infrastructure:** AWS (EC2/ECS, ALB, RDS, ElastiCache, S3, CloudFront)

## 🚀 Quick Start (Docker)

The repository includes a complete `docker-compose.yml` for instantly provisioning Redis, Postgres, and the Spring Boot application.

1. A default `.env` file is provided in the root directory. Feel free to tweak credentials.
2. Start the services:
   ```bash
   docker compose up --build
   ```
3. The backend will be available at `http://localhost:8080`.

## 💻 Local Development

### Prerequisites
- **Java 21**
- **Maven**
- **Redis** (running on `localhost:6379`)
- **PostgreSQL** (running on `localhost:5432`, DB/User/Pass: `chess/chess/chess`)

### Running the Application
```bash
mvn spring-boot:run
```
*The application runs with the `dev` profile by default (see `src/main/resources/application.yml`).*

## 📚 Documentation

Detailed documentation on the system's domains and contracts can be found in the [`docs/`](docs/) directory:

- 🏗️ [`01-overview.md`](docs/01-overview.md) — Architecture overview, key flows, concurrency model.
- 🔌 [`02-rest-api.md`](docs/02-rest-api.md) — REST API contracts (Endpoints & Payloads).
- ⚡ [`03-websocket-api.md`](docs/03-websocket-api.md) — WebSocket/STOMP contracts (Handshake, Topics, Payloads).
- 💾 [`04-data-model.md`](docs/04-data-model.md) — Redis Key schemas, DB schemas, and game lifecycle states.
- 🛠️ [`05-ops-runbook.md`](docs/05-ops-runbook.md) — Configuration, environment variables, deployment notes, troubleshooting.
- 🤖 [`COMPUTER_PLAY_ARCHITECTURE.md`](docs/COMPUTER_PLAY_ARCHITECTURE.md) — Scalable "vs Computer" mode architecture.
