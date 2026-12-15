# API reference

[Back to README](../README.md)

The base address in development is `http://localhost:8084`. Requests and responses are JSON unless noted. Send the token as `Authorization: Bearer <token>`.

This is an overview of the main endpoints; the controllers in `src/main/java/com/justwatch/api/controller/` are the complete source.

## Access levels

| Path | Who can use it |
|---|---|
| `/api/auth/**`, `/health` | Everyone |
| `GET` on `/api/videos`, `/api/genres`, `/api/trending`, `/api/home/rows`, `/api/users`, `/api/media`, `/api/avatars` | Everyone |
| `/api/me/**`, `/api/reports` | Signed-in users |
| `/api/admin/**`, `/api/tmdb/**` | `ADMIN`, `SUPERADMIN` |
| `/api/admin/audit/**` | `SUPERADMIN` |

## Authentication

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/auth/register` | Create an account |
| POST | `/api/auth/verify-email` | Confirm the email address |
| POST | `/api/auth/resend-verification` | Send a new verification code |
| POST | `/api/auth/login` | Sign in |
| POST | `/api/auth/login/verify` | Complete the admin second step |
| POST | `/api/auth/login/resend` | Send a new admin code |
| POST | `/api/auth/forgot-password` | Request a reset code |
| POST | `/api/auth/verify-reset-code` | Check the reset code |
| POST | `/api/auth/reset-password` | Set a new password |
| POST | `/api/auth/support/tickets` | Open a ticket without a session, for example to appeal a ban |

## Catalog

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/home/rows` | Home page rows |
| GET | `/api/videos` | Browse films |
| GET | `/api/videos/search` | Search |
| GET | `/api/videos/search/suggestions` | Search suggestions |
| GET | `/api/videos/discover` | Filtered discovery |
| GET | `/api/videos/top-rated` | Highest rated |
| GET | `/api/videos/new-releases` | Newest |
| GET | `/api/videos/by-genre/{genre}` | One genre |
| GET | `/api/videos/{id}/full-detail` | Film page |
| GET | `/api/videos/{id}/extras` | Cast, director and other details |
| GET | `/api/videos/{id}/comments` | Comments |
| GET | `/api/videos/{id}/comments/{commentId}/replies` | Replies |
| GET | `/api/genres` | Genres |
| GET | `/api/trending` | Trending films |
| GET | `/api/media/stream/{filename}` | Video stream |
| GET | `/api/media/subtitles/{videoId}/{lang}` | Subtitles (WebVTT) |

## Signed-in user

| Method | Path | Purpose |
|---|---|---|
| GET, PATCH, DELETE | `/api/me` | Profile and account deletion |
| PATCH | `/api/me/password` | Change password; returns a new token |
| POST | `/api/me/sessions/revoke` | Sign out other devices |
| GET | `/api/me/login-history` | Recent sign-ins |
| GET | `/api/me/videos/{videoId}/state` | The user's state for a film |
| POST, DELETE | `/api/me/likes/{videoId}` | Like or unlike |
| PUT | `/api/me/ratings/{videoId}` | Rate |
| POST, DELETE | `/api/me/watchlist/{videoId}` | Edit the watchlist |
| POST, DELETE | `/api/me/must-watch/{videoId}` | Edit the "Must Watch" list |
| PUT | `/api/me/progress/{videoId}` | Save the resume position |
| GET | `/api/me/continue-watching` | Unfinished films |
| POST | `/api/me/watch-time/{videoId}` | Report playing time |
| GET | `/api/me/watch-time/{videoId}/gate` | Which interactions are unlocked |
| POST | `/api/me/comments/{videoId}` | Comment |
| POST | `/api/me/replies/{commentId}` | Reply |
| PATCH, DELETE | `/api/me/comments/{commentId}` | Edit or delete an own comment |
| GET | `/api/me/live` | Live signals (Server-Sent Events) |
| GET | `/api/me/messages/conversations` | Conversations |
| GET, POST | `/api/me/messages/{userId}` | Read or send messages |
| GET | `/api/me/notifications` | Notifications |
| GET | `/api/me/quests` | Quests and progress |
| GET, POST | `/api/me/support/tickets` | Support tickets |
| POST | `/api/reports` | Report content |

## Administration

| Base path | Purpose |
|---|---|
| `/api/admin/stats` | Statistics and data quality |
| `/api/admin/users` | Accounts, roles and user activity |
| `/api/admin/videos` | Films and genre renaming |
| `/api/admin/comments` | Moderation and spoiler marks |
| `/api/admin/reports` | User reports |
| `/api/admin/sanctions` | List and revoke sanctions |
| `/api/admin/users/{userId}/sanctions` | Sanction a user |
| `/api/admin/support` | Tickets and staff roles |
| `/api/admin/tags`, `/api/admin/quests` | Titles and quests |
| `/api/admin/audit` | Audit log |
| `/api/tmdb` | Search and import from TMDB |

## Status codes

| Code | Meaning |
|---|---|
| 400 | Invalid input |
| 401 | Missing or invalid session |
| 403 | Signed in, but not allowed |
| 404 | Not found |
| 429 | Too many requests; some responses include `retryAfterSeconds` |
