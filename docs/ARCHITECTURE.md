# Architecture and design decisions

[Back to README](../README.md)

## Layers

| Layer | Responsibility |
|---|---|
| Controller | HTTP, input validation, response status |
| Service | Business rules, permissions that depend on data, transactions |
| Repository | Queries |
| Entity | One database table |
| DTO | The shape of requests and responses |

URL-level permissions are kept in `SecurityConfig`. Rules that depend on data, such as "only the site owner can act on an admin", are in the services.

## Main data areas

| Area | Examples of stored data |
|---|---|
| Accounts | Users, verification and reset tokens, password history, sign-in history and challenges |
| Catalog | Films, plus extra details such as cast and director |
| Activity | Watch time, resume position, history, watchlist, likes, ratings, "Must Watch" |
| Community | Comments and replies, messages, blocks, notifications, reports |
| Moderation | Sanctions, banned IP addresses, audit log |
| Support | Tickets, ticket messages, staff roles and their categories |
| Rewards | Quests, levels, per-user baselines, titles |

## Decisions and trade-offs

### Entities refer to each other by ID

Most entities store plain ID columns instead of JPA relations. This avoids hidden lazy loading and makes each query visible in the code. The cost is that the application must load related rows in batches and clean them up itself. `AccountDeletionService` is the single path for deleting an account, and a test fails if a new user-owned entity is forgotten there.

### Watch time and resume position are separate

Resume position answers "where do I continue?" and may jump freely. Watch time answers "how much did they really watch?" and only grows at the speed of real time. Combining them would let users bypass the watch requirement.

### Live updates contain signals only

The SSE stream says that something changed; the browser then uses the ordinary endpoint to read it. Authorization therefore stays in one place, and a user banned while connected cannot read content through the stream. The browser reads the stream with `fetch`, because `EventSource` cannot send an authorization header.

### 401 and 403 have different meanings

`401` means the session is missing or invalid, and the web app signs the user out. `403` means the user is signed in but not allowed to do this. Mixing them up would sign people out by mistake.

### In-memory state

Rate limits, live connections and the catalog cache are in memory. This keeps a single-server setup simple. Running several servers would require a shared store such as Redis.

### Schema management

Hibernate adds missing tables and columns, and `SchemaPatches` handles what it cannot do, such as trigram indexes and outdated enum constraints. This was practical while the model changed quickly. Flyway is included but disabled; moving to versioned migrations is planned before any production deployment.

### Audit log

Admin services record a specific action with before and after values, in the same transaction as the change. A fallback writes a generic entry if an endpoint forgets. Only the site owner can read the log.

### Caching

The cache holds only results that are the same for everyone and expires after 60 seconds (10 minutes for genres). It is cleared when an admin changes films or genres. Simultaneous requests for the same entry trigger one database load.

## Authentication flow

1. The user submits an email and password. The attempt is counted **before** the password is checked, so parallel requests cannot slip past the limit.
2. Members receive a token. Admins receive a challenge and a six-digit code by email.
3. The code works only with the challenge given to the browser that entered the correct password. Both are stored as hashes.
4. The token carries the session version and whether the second step was completed. Admin endpoints reject tokens without it.

Test administrators under a configured `.test` domain can be exempted from the code. Leave `TWO_FACTOR_EXEMPT_DOMAIN` empty outside local development.

## Testing approach

| Type | Purpose |
|---|---|
| Service tests | Business rules with mocked dependencies and a controllable clock |
| Web-layer tests | Validation, status codes and the authorization matrix |
| H2 repository tests | Portable queries, quickly |
| PostgreSQL tests (`*IT`) | Native queries, which H2 cannot verify |
| Mutation tests | Whether the service tests really detect broken logic |
