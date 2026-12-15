<p align="center">
  <img src="frontend/public/logo.png" alt="CineZone" width="360">
</p>

<p align="center">
  A full-stack movie platform: discover, watch, rate and discuss films,<br>
  with live messaging, a complete moderation panel and a Turkish-language ticket classifier.
</p>

<p align="center">
  <img alt="Java 21" src="https://img.shields.io/badge/Java-21-orange">
  <img alt="Spring Boot 3.4" src="https://img.shields.io/badge/Spring%20Boot-3.4-6DB33F">
  <img alt="React 18" src="https://img.shields.io/badge/React-18-61DAFB">
  <img alt="PostgreSQL 16" src="https://img.shields.io/badge/PostgreSQL-16-4169E1">
  <img alt="Docker" src="https://img.shields.io/badge/Docker-database-2496ED">
  <img alt="PyTorch" src="https://img.shields.io/badge/PyTorch-BERTurk-EE4C2C">
</p>

## Contents

- [What is CineZone?](#what-is-cinezone)
- [Features](#features)
- [Tech stack and why](#tech-stack-and-why)
- [Architecture](#architecture)
- [How the interesting parts work](#how-the-interesting-parts-work)
- [Machine learning](#machine-learning)
- [Getting started](#getting-started)
- [Testing](#testing)
- [Project structure](#project-structure)
- [What is not in this repository](#what-is-not-in-this-repository)
- [FAQ](#faq)
- [Roadmap](#roadmap)
- [Known limitations](#known-limitations)

## What is CineZone?

CineZone is a movie website built from three parts:

| Part | Folder | What it does |
|---|---|---|
| REST API | `src/` | Business rules, security, database access, video streaming, email |
| Web app | `frontend/` | Single-page application for visitors, members and administrators |
| Machine learning | `ml/` | Trains and evaluates a Turkish support-ticket classifier |

Film information comes from [TMDB](https://www.themoviedb.org/). Trailers play from YouTube, and films stored on the server are streamed by the API itself.

The central idea is that **interaction has to be earned**. You cannot comment on, like or rate a film until you have really watched part of it, and the server, not the browser, decides how much you watched.

> The user interface and code comments are in Turkish, the language of the target audience. Code identifiers and this documentation are in English.

More detail: [Architecture and design decisions](docs/ARCHITECTURE.md) · [API reference](docs/API.md) · [Machine learning](docs/MACHINE_LEARNING.md)

## Features

**Visitors**
- Home page with trending, top-rated, new and genre rows
- Browsing, filters, search suggestions, and search by Turkish or original title
- Film pages with trailer, cast, director, certification and similar films

**Members**
- Registration with email verification, password reset by emailed code, sign-in alerts and sign-in history
- Video player with resume position, playback speed and subtitles (`.srt` / `.vtt`)
- Comments, replies, likes, ratings, watchlist and a "Must Watch" list on the public profile
- Live private messages with read receipts, typing indicator, blocking and offline queueing
- Levelled quests that award profile titles
- Notifications, support tickets, and reporting of other users' content
- "Sign out on all devices" and account deletion

**Administrators**
- Dashboard, statistics and data-quality overview
- User, film, genre, comment, report, quest and title management
- Importing films from TMDB, one by one or in bulk
- Sanctions: warning, comment ban, message ban, timeout, account ban and IP ban
- Support inbox in which each ticket reaches the staff responsible for its category
- Emailed second step at sign-in, and an audit log only the site owner can read

## Tech stack and why

### Backend

| Technology | Why it is used |
|---|---|
| **Java 21** | Long-term-support release. Virtual threads deliver live updates, so one slow client does not hold up the others |
| **Spring Boot 3.4** | Web, validation, scheduling, mail and dependency injection in one consistent framework |
| **Spring Security + JWT** | Stateless authentication. URL authorization rules live in one file, `SecurityConfig` |
| **Spring Data JPA / Hibernate** | Less boilerplate for ordinary queries, with native SQL where PostgreSQL features are needed |
| **PostgreSQL 16** | The data is highly relational. The `pg_trgm` extension also gives indexed "contains" search without a separate search engine |
| **Caffeine** | Short in-memory cache for catalog results that are the same for every visitor |
| **Server-Sent Events** | Live updates only need to travel from server to browser, so SSE is simpler than WebSocket |
| **BCrypt** | Slow, salted password hashing |

### Frontend

| Technology | Why it is used |
|---|---|
| **React 18** | Component-based interface with many interactive screens |
| **Vite** | Fast development server and optimized production build |
| **Redux Toolkit** | Shared state such as the session, messages and notifications |
| **React Router** | Client-side routes with guards for guests, members, admins and the site owner |
| **Axios** | One HTTP client that adds the token and handles expired sessions |
| **Bootstrap 5 + custom CSS** | Responsive base with the project's own theme |
| **Chart.js** | Admin statistics |

### Data, testing and machine learning

| Technology | Why it is used |
|---|---|
| **Docker** | Runs PostgreSQL in an isolated, reproducible way ([details](#why-does-the-database-run-in-docker)) |
| **JUnit 5, Mockito, AssertJ** | Unit and web-layer tests |
| **H2** | Fast in-memory database, so ordinary tests need no Docker |
| **Testcontainers** | Runs PostgreSQL-specific queries against a real PostgreSQL |
| **JaCoCo and PIT** | Coverage gate and mutation testing |
| **PyTorch, Transformers** | Fine-tuning BERTurk |
| **scikit-learn** | TF-IDF baseline and evaluation metrics |

## Architecture

```mermaid
flowchart LR
    B["Browser<br/>React SPA :3000"]
    subgraph API["Spring Boot API :8084"]
        F["Security filter<br/>JWT, bans"] --> C["Controllers"]
        C --> S["Services<br/>business rules"]
        S --> R["Repositories"]
    end
    DB[("PostgreSQL 16<br/>Docker :5433")]
    B -- "REST / JSON" --> F
    S -. "live signals (SSE)" .-> B
    R --> DB
    S --> T["TMDB API"]
    S --> M["SMTP (Gmail)"]
    S --> D["Local video files"]
    ML["ml/ : BERTurk classifier"] -. "planned" .-> S
```

A request goes through these steps:

1. The security filter validates the token and loads the user. Disabled, banned and signed-out sessions are treated as anonymous.
2. `SecurityConfig` checks whether that role may call the URL.
3. The controller validates input and calls a service.
4. The service applies the business rules and uses repositories to reach the database.
5. Errors become consistent JSON responses in `GlobalExceptionHandler`.

## How the interesting parts work

### Real watch time, not player position

If the rule were "reach minute 20", anyone could drag the slider. Instead, the player periodically reports playing time and the server:

- never credits more than the real time that has passed since the last credit, across all films together
- credits at most 60 seconds per report
- caps each film at its own duration

Skipping ahead, 2x speed, two open tabs and forged requests therefore gain nothing. Commenting, replying, liking and rating need **20 minutes** (or the whole film if it is shorter). Adding to "Must Watch" needs **75%** of the film.

### Live messaging

```mermaid
sequenceDiagram
    participant A as Sender
    participant S as API
    participant D as PostgreSQL
    participant B as Recipient
    B->>S: opens GET /api/me/live (SSE)
    A->>S: POST message
    S->>D: save and commit
    S-->>B: signal: "message from user A"
    B->>S: GET the conversation
    S-->>B: message content
```

The live channel carries only a signal, never the text. Content is always fetched through the normal, authorized endpoint. Signals are sent after the database commit, so the recipient never reads old data.

### Security

- **Immediate bans.** The user is checked on every request, so a ban does not wait for the token to expire.
- **Session revocation.** Changing the password or signing out everywhere invalidates older tokens.
- **Second step for admins.** A six-digit emailed code that expires after 5 minutes and allows 5 attempts.
- **Brute-force protection.** In 15 minutes, at most 10 attempts per account and IP address, and 50 per IP address. Limits are never based on the email alone, because then anyone could lock another person out.
- **Safe file streaming.** Only known video types that are registered to a film can be served.
- **Audit log.** The entry is saved in the same transaction as the admin action: both succeed or neither does.
- **Secrets** come from environment variables or `.env`, never from source code.

### Quests and titles

Progress is calculated from existing activity tables instead of separate counters that could drift. A baseline is stored when a quest becomes active, so earlier activity is not counted. Obvious filler comments such as "aaaaa" do not count either.

### Support ticket routing

Every ticket has one of eight categories. Staff roles define which categories each admin handles. If nobody covers a category, the ticket goes to the site owner. Banned users can still appeal from the sign-in page.

### Search and performance

- Trigram indexes make "contains" searches usable on a large catalog.
- Shared catalog results are cached for 60 seconds. Personal data is never cached there.
- Related records are loaded in batches to avoid N+1 queries.
- Pages are downloaded on demand, so visitors never download the admin panel.

## Machine learning

The first model reads the subject and message of a Turkish support ticket and predicts its category. [BERTurk](https://huggingface.co/dbmdz/bert-base-turkish-cased) was fine-tuned and compared with a simple TF-IDF and logistic regression baseline:

| Data set | Examples | BERTurk | TF-IDF baseline |
|---|---:|---:|---:|
| Validation | 249 | **97.2%** | 93.2% |
| Hard boundary cases | 80 | 96.2% | 96.2% |
| New test set | 80 | **92.5%** | 90.0% |

These numbers need context: the data is **synthetic**, and on the new test set the difference is only two examples. The results are promising, but do not prove that BERTurk is better on real tickets. The model is **not connected to the API yet**; users currently choose the category themselves.

Data design, training and evaluation are explained in [docs/MACHINE_LEARNING.md](docs/MACHINE_LEARNING.md).

## Getting started

### Requirements

- Java 21
- Node.js 20 or newer
- Docker Desktop
- A free [TMDB API key](https://www.themoviedb.org/settings/api)
- A Gmail account with an [app password](https://support.google.com/accounts/answer/185833), for verification and sign-in codes
- Python 3.10 or newer, only for `ml/`

Development is done on Windows, and a few upload paths are still Windows-specific (see [Known limitations](#known-limitations)).

### 1. Get the code

```bash
git clone https://github.com/barisyaldz/cinezone.git
cd cinezone
```

### 2. Configure

Copy `.env.example` to `.env` and fill in the values. The file explains each one.

### 3. Start the database

```bash
docker compose up -d
```

### 4. Start the API

```bash
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```

The API runs at `http://localhost:8084`; `/health` shows whether it is up. Tables are created on the first start, together with the administrator account from `.env`.

### 5. Start the web app

```bash
cd frontend
npm install
npm run dev
```

Open `http://localhost:3000`.

### 6. Add films

The catalog starts empty. Sign in as the administrator, open the TMDB page in the admin panel and import films. Films without both a poster and a trailer are not listed.

To play a full film, put a video file you have the right to use in the folder set by the `APP_MEDIA_DIR` environment variable, and enter its file name on the film's edit page.

On Windows, once the database container exists and Maven is installed, `baslat.bat` starts everything and `durdur.bat` stops the API and web app.

## Testing

| Command | What it runs |
|---|---|
| `./mvnw test` | Unit and web-layer tests. No Docker or network needed once dependencies are downloaded |
| `./mvnw verify` | Also runs PostgreSQL integration tests (Docker required) and the coverage gate |
| `./mvnw test-compile org.pitest:pitest-maven:mutationCoverage` | Mutation tests (slow) |
| `cd frontend && npm run build` | Frontend build check |

The suite includes an authorization matrix that checks which roles can reach which endpoints, and tests for time-based rules that use a controllable clock instead of waiting.

**What is mutation testing?** PIT deliberately breaks the code, for example by turning `>` into `>=`, and checks that a test fails. It shows whether tests verify behaviour or merely execute lines.

## Project structure

```text
cinezone/
├── src/main/java/com/justwatch/api/
│   ├── config/        Security, CORS, async work, startup schema patches
│   ├── controller/    REST endpoints
│   ├── dto/           Request and response objects
│   ├── exception/     Typed errors and the global handler
│   ├── model/         Database entities and enums
│   ├── repository/    Database queries
│   ├── security/      JWT creation, request filter, two-step policy
│   ├── service/       Business rules
│   └── util/          Small helpers
├── src/test/          Unit, web-layer and PostgreSQL tests
├── frontend/src/
│   ├── api/           HTTP calls
│   ├── components/    Reusable interface parts
│   ├── features/      Redux slices
│   ├── layouts/       Public, sign-in and admin layouts
│   ├── pages/         Screens
│   └── utils/         Route guards and helpers
├── ml/                Data preparation, training and evaluation
├── scripts/           Start/stop and sample-data scripts
├── docs/              Detailed documentation
└── docker-compose.yml PostgreSQL for development
```

`com.justwatch.api` is the project's original working name. CineZone is not affiliated with JustWatch.

## What is not in this repository

| Not included | Reason |
|---|---|
| `.env` | Passwords and API keys. Use `.env.example` as the template |
| Database and backups | Personal data; tables are created automatically |
| Films and uploaded images | Copyright, privacy and size |
| Trained model weights | Too large for Git; can be reproduced with the scripts in `ml/` |
| `node_modules/`, `target/`, `dist/` | Generated by the build tools |

## FAQ

### Why does the database run in Docker?

- **Same version everywhere.** Everyone gets PostgreSQL 16 regardless of operating system.
- **One command.** `docker compose up -d` replaces installing and configuring a database server.
- **Isolation.** It does not interfere with another PostgreSQL on the computer, which is why it uses port 5433 instead of 5432.
- **Durable data.** Files live in a Docker volume, so recreating the container keeps the data. `docker compose down -v` deletes it.
- **Consistency with tests.** Integration tests also start a real PostgreSQL in a container.

### Why is only the database in Docker?

During development, running the API and web app directly gives faster restarts and easier debugging. Containers for them would be useful when the project is deployed.

### Why PostgreSQL rather than MongoDB?

Users, films, comments, ratings, messages and sanctions are strongly connected and need transactions and uniqueness guarantees. That is what relational databases are good at.

### Why SSE rather than WebSocket?

Only the server needs to push. Messages are sent with ordinary POST requests, so validation, permissions and rate limits work as they do everywhere else.

### Why doesn't a JWT make bans slow to take effect?

Usually a JWT stays valid until it expires. Here, the filter also checks the user's current state on every request. That costs database queries, and in return bans and sign-outs are immediate.

### Why is a simple baseline included in the ML work?

Without one, a high score says little. If a small, fast model performs equally well, it may be the better choice.

### Where does the film data come from?

From TMDB. This product uses the TMDB API but is not endorsed or certified by TMDB.

## Roadmap

### Planned AI models

| Model | Input | Output | Status |
|---|---|---|---|
| **Ticket routing** | Support ticket text | Ticket category, used to route it to the right admins | Trained and evaluated; API integration is next |
| **Mood-based recommendation** | A free-text prompt describing how the user feels or what they want | Detected mood and genre, then film suggestions | Model prepared separately; to be added to this repository and integrated |
| **Spoiler detection** | Film comment | Whether the comment reveals the plot | Planned; admins currently mark spoilers by hand, and marked comments are blurred |

### Platform

- Better similar-film ranking based on series, genres, plot similarity and quality
- Versioned database migrations with Flyway
- Continuous integration
- Adaptive video quality (HLS)

## Known limitations

- Live connections, rate limits and the cache are kept in memory, so the API is designed to run as a single instance.
- Avatar and title images are stored under the fixed path `C:/api/uploads/avatars/`.
- CORS allows only local development addresses; a deployment needs its own settings.
- Film streaming does not require signing in.
- Approximate sign-in location is looked up through ip-api.com, which receives the user's public IP address. Set `APP_GEOIP_ENABLED=false` to turn it off.
- The frontend has no automated tests yet.

## Author

**Barış** · [@barisyaldz](https://github.com/barisyaldz)
