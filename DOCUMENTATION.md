# RideShare — Current Project Documentation

> Up-to-date technical reference covering architecture, API contracts, Flyway migrations (`V1` + `V2`), security & rate limiting, concurrency test, async email notifications, configuration, and deployment.

---

## 1. Project Overview

**RideShare** is a full-stack carpooling web application connecting drivers with spare seats to passengers looking to share travel costs along matching routes.

- **Backend (`RideShare/`):** Java 21 + Spring Boot **4.1.4**, feature-packaged REST API, MySQL 8.4 + Flyway (`ddl-auto=validate`)
- **Frontend (`rideshare-frontend/`):** React **19** + **Vite 6** SPA (dev port `3000`, build output `dist/`), Bootstrap 5, Axios, React Router 7
- **Account Model:** Unified commuter model — every registered or Google-authenticated account receives `Role.USER` on the server and can both publish rides (driver) and request seats (passenger).

---

## 2. Tech Stack

### Backend (`RideShare/`)
| Technology | Version | Purpose |
|---|---|---|
| Java | `21` (LTS) | Runtime |
| Spring Boot | `4.1.4` | Web MVC, Security, Data JPA, Validation, Actuator, Mail |
| JJWT (`api`/`impl`/`jackson`) | `0.13.0` | HS256 JWT signing & verification (`verifyWith`/`signWith`) |
| Google API Client | `2.2.0` | Server-side Google ID token verification |
| Flyway (`spring-boot-starter-flyway` + `flyway-mysql`) | Managed | Versioned SQL migrations (`V1`, `V2`) |
| Bucket4j (`bucket4j_jdk17-core`) | `8.23.0` | In-memory token-bucket rate limiting (`429` + `Retry-After`) |
| Spring Mail (`spring-boot-starter-mail`) | Managed | Async post-commit SMTP email notifications (disabled by default) |
| MySQL Connector/J | Managed | JDBC driver |
| springdoc-openapi-starter-webmvc-ui | `3.0.0` | OpenAPI 3 / Swagger UI (`/swagger-ui.html`) |
| JUnit 5 + Mockito + Testcontainers (`testcontainers-mysql`) | `2.0.5` | Unit tests + real MySQL 8.4 integration & concurrency tests |

### Frontend (`rideshare-frontend/`)
| Technology | Version | Purpose |
|---|---|---|
| React / React DOM | `^19.2.7` | UI |
| Vite / `@vitejs/plugin-react` | `^6.3.5` / `^4.3.4` | Dev server (port `3000`) & bundler (`dist/`) |
| React Router DOM | `^7.18.1` | SPA routing + `ProtectedRoute` + `404` catch-all |
| Axios | `^1.18.1` | API client with JWT injection, `401` redirect & friendly `429` message |
| Bootstrap | `^5.3.8` | Grid, components, navbar collapse |
| `@react-oauth/google` | `^0.13.5` | Google Identity Services login |
| React Toastify | `^11.1.0` | Toast feedback |

---

## 3. Architecture & Request Flow

```mermaid
flowchart LR
    Browser["User Browser"] -->|"SPA (port 3000 / Vercel)"| Frontend["React + Vite Frontend"]
    Browser -->|"Google ID Token"| Google["Google OAuth2"]
    Frontend -->|"REST + Bearer JWT"| Filter["JwtFilter → RateLimitFilter (Bucket4j)"]
    Filter --> Backend["Spring Boot 4.1.4 (non-root JRE 21)"]
    Backend -->|"JPA + Flyway (validate)"| MySQL["MySQL 8.4"]
    Backend -->|"AFTER_COMMIT @Async"| Mail["EmailNotificationService (SMTP, optional)"]
```

---

## 4. Repository Structure

```text
RideShareFullStack/
├── .github/workflows/ci.yml           # Backend verify (incl. Testcontainers) + frontend build
├── .env.example                       # Root env template for Docker Compose
├── .gitignore                         # Ignores .env, .env.local, node_modules, dist, target
├── docker-compose.yml                 # MySQL 8.4 + backend (8080) + frontend (3000)
├── RideShare/
│   ├── Dockerfile                     # Multi-stage, non-root `app` user, healthcheck
│   ├── .env.example                   # Backend env var template
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/projects/RideShare/
│       │   ├── RideShareApplication.java
│       │   ├── auth/                  # /auth/register, /auth/login, /auth/google-login
│       │   ├── user/                  # /users/profile, Role, User
│       │   ├── ride/                  # RideStatus (ACTIVE/CANCELLED), soft cancel, search spec
│       │   ├── booking/               # BookingStatus, locking, events/ (BookingNotificationEvent & Listener)
│       │   ├── review/                # Completed-only, unique (reviewer_id, ride_id)
│       │   └── common/
│       │       ├── config/            # AsyncConfig, CorsConfig, DatabaseSeeder (@Profile("dev")), OpenApiConfig, PasswordConfig
│       │       ├── dto/               # ApiErrorResponse, PageResponse
│       │       ├── exception/         # GlobalExceptionHandler (400/401/403/404/405/409/415/500)
│       │       ├── notification/      # EmailNotificationService (swallows SMTP errors, disabled by default)
│       │       └── security/          # JwtFilter, JwtService, RateLimitFilter, SecurityConfig, handlers
│       ├── main/resources/
│       │   ├── application.properties      # No default profile
│       │   ├── application-dev.properties  # localhost DB, show-sql=true, port 3000 CORS
│       │   ├── application-prod.properties # show-sql=false, health details never
│       │   └── db/migration/
│       │       ├── V1__init_schema.sql
│       │       └── V2__add_ride_status_and_unique_review.sql
│       └── test/java/com/projects/RideShare/
│           ├── RideShareApplicationTests.java
│           ├── auth/service/AuthServiceTest.java
│           ├── booking/ConcurrentBookingIntegrationTest.java  # 10 threads vs last seat on MySQL 8.4 (runs in CI)
│           ├── booking/event/BookingNotificationListenerTest.java
│           ├── booking/service/BookingServiceTest.java
│           ├── common/exception/GlobalExceptionHandlerTest.java
│           ├── common/notification/EmailNotificationServiceTest.java
│           ├── common/security/JwtServiceTest.java
│           ├── common/security/RateLimitFilterTest.java
│           ├── review/service/ReviewServiceTest.java
│           └── ride/service/RideServiceTest.java
└── rideshare-frontend/
    ├── Dockerfile                     # Multi-stage Vite build + nginx-unprivileged
    ├── nginx.conf                     # SPA fallback + static cache headers
    ├── .env.example
    ├── index.html
    ├── vite.config.js                 # Port 3000, outDir dist
    └── src/
        ├── main.jsx
        ├── App.jsx                    # Public, ProtectedRoute group, * -> NotFoundPage
        ├── components/                # Navbar, ProtectedRoute
        ├── services/api.js            # VITE_API_BASE_URL, JWT/401/429 interceptors, formatDeparture()
        └── pages/                     # Landing, Login, Dashboard, CreateRide, MyBookings, DriverBookings, Reviews, Profile, NotFound
```

---

## 5. REST API Reference

All endpoints except `/auth/*`, `/actuator/health/**`, and Swagger/OpenAPI docs require `Authorization: Bearer <JWT>`.

### Authentication (`/auth`) — Rate-limited (default 10 req / 60s per IP)
| Method | Path | Response |
|---|---|---|
| `POST` | `/auth/register` | `201` `AuthResponse` (assigns `Role.USER` server-side) |
| `POST` | `/auth/login` | `200` `AuthResponse` (unified `401 "Invalid email or password"`) |
| `POST` | `/auth/google-login` | `200` `AuthResponse` |

### Users (`/users`)
| Method | Path | Description |
|---|---|---|
| `GET` | `/users/profile` | Authenticated user's `UserProfileResponse` |

### Rides (`/rides`)
| Method | Path | Description |
|---|---|---|
| `POST` | `/rides` | Create ride (`201`, status `ACTIVE`) |
| `GET` | `/rides`, `/rides/search` | Paginated flexible search (`ACTIVE` rides only) |
| `GET` | `/rides/mine` | Authenticated driver's rides (includes `ACTIVE` and `CANCELLED`) |
| `GET` | `/rides/{id}` | Single ride details |
| `PUT` | `/rides/{id}` | Update ride (owner only; `409` if cancelled) |
| `PUT` | `/rides/{id}/cancel` | Soft-cancel ride + cancel `PENDING`/`APPROVED` bookings + restore seats atomically + queue passenger cancellation emails |

### Bookings (`/bookings`) — `POST /bookings` rate-limited (default 20 req / 60s per user)
| Method | Path | Description |
|---|---|---|
| `POST` | `/bookings` | Request seat(s) (`201`, pessimistic lock; blocks cancelled/departed rides; emails driver) |
| `GET` | `/bookings` | Passenger's bookings (`PageResponse<BookingResponse>`) |
| `GET` | `/bookings/driver` | Driver's incoming requests (`PageResponse<BookingResponse>`) |
| `PUT` | `/bookings/{id}/approve` | `PENDING → APPROVED` (driver only; emails passenger) |
| `PUT` | `/bookings/{id}/reject` | `PENDING → REJECTED` + restores seats (driver only; emails passenger) |
| `PUT` | `/bookings/{id}/cancel` | `PENDING/APPROVED → CANCELLED` + restores seats (passenger or driver; emails passenger) |
| `PUT` | `/bookings/{id}/complete` | `APPROVED → COMPLETED` (driver only; **only after departure time**) |

### Reviews (`/reviews`)
| Method | Path | Description |
|---|---|---|
| `POST` | `/reviews` | Create review (`{ revieweeId, rideId, rating 1–5, comment }`, `201`; requires `COMPLETED` booking for that ride; **one review per passenger per ride**) |
| `GET` | `/reviews` | Paginated reviews (optional `revieweeId`) |
| `DELETE` | `/reviews/{id}` | Delete own review (`204`, author only) |

### Error Format & Status Codes
Standardized JSON `ApiErrorResponse` (`timestamp`, `status`, `error`, `message`, `path`, `fieldErrors`):
- `400` validation failure, malformed JSON, missing parameter, bad request
- `401` missing/invalid JWT or invalid credentials
- `403` ownership violation or review without completed booking
- `404` missing entity or unknown URL (`NoResourceFoundException` / `NoHandlerFoundException`)
- `405` wrong HTTP method (`HttpRequestMethodNotSupportedException`)
- `409` duplicate email, duplicate review, insufficient seats, cancelled ride, completing before departure, optimistic lock conflict
- `415` unsupported content type
- `429` rate limit exceeded (includes `Retry-After` header)

---

## 6. Database Schema & Migrations

- **`V1__init_schema.sql`** *(immutable — never edited)*: `users`, `rides`, `bookings`, `reviews` with FK constraints, indexes, `@Version` columns, `DECIMAL(10,2)` prices, `DATETIME(6)` timestamps.
- **`V2__add_ride_status_and_unique_review.sql`**:
  1. Adds `rides.status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'` and `idx_rides_status_departure`.
  2. Deduplicates any existing duplicate non-null `(reviewer_id, ride_id)` reviews (keeping the latest row with the highest `id`).
  3. Adds `UNIQUE CONSTRAINT uk_reviews_reviewer_ride (reviewer_id, ride_id)`.

---

## 7. Rate Limiting (Bucket4j) & Its Limits

`RateLimitFilter` uses **in-memory** token buckets (`ConcurrentHashMap<String, Bucket>`):
- Auth endpoints (`POST /auth/login`, `/auth/register`, `/auth/google-login`): keyed by client IP (`X-Forwarded-For` first entry or `remoteAddr`). Default: **10 requests / 60s**.
- Booking endpoint (`POST /bookings`): keyed by authenticated user email (falls back to IP). Default: **20 requests / 60s**.
- Exceeding a limit returns HTTP `429` with `Retry-After` (seconds) and JSON error body; Axios displays a friendly wait message.

**Known limits of this approach:**
- **Single-instance only:** buckets live in JVM memory, so horizontally scaled replicas do not share limits.
- **Resets on restart:** restarting the container clears all counters.
- **Memory growth:** unbounded `ConcurrentHashMap` can accumulate keys from many unique IPs (for larger scale, switch to Bucket4j + Redis or Caffeine/TTL eviction).
- **Proxy spoofing:** trusting `X-Forwarded-For` requires running behind a trusted reverse proxy (like Render's load balancer) that overwrites/appends it correctly.

---

## 8. Async Post-Commit Email Notifications

- `BookingService` and `RideService` publish immutable `BookingNotificationEvent` records via `ApplicationEventPublisher`.
- `BookingNotificationListener` runs with `@Async` + `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`, so:
  - Emails are sent **only if** the database transaction commits (rolled-back transactions never send phantom emails).
  - Email latency never blocks the HTTP response.
  - Because the event holds plain strings/numbers (no JPA entities), there are no `LazyInitializationException` errors on the async thread.
- `EmailNotificationService` is disabled by default (`MAIL_ENABLED=false`) and uses `ObjectProvider<JavaMailSender>`, so startup works without SMTP credentials. Any mail send error is caught and logged as a warning so it never fails the booking.

---

## 9. Deployment Steps

1. **Backend (Render):**
   - Set `SPRING_PROFILES_ACTIVE=prod` (required — there is no default profile).
   - Set `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `JWT_SECRET` (fresh 256-bit Base64 key), `CORS_ALLOWED_ORIGINS` (your Vercel URL), `GOOGLE_CLIENT_ID`.
   - Optional: configure `RATE_LIMIT_*` overrides or `MAIL_ENABLED=true` + SMTP vars.
   - Flyway automatically applies `V1` and `V2` on startup. (If migrating an existing DB with duplicate reviews, inspect/back them up first.)
2. **Frontend (Vercel):**
   - Ensure `VITE_API_BASE_URL` and `VITE_GOOGLE_CLIENT_ID` are configured (not `REACT_APP_*`).
   - Output Directory: `dist`.
3. **CI (GitHub Actions):**
   - Push to `main` (or open a PR) to run `./mvnw -B verify` (including `ConcurrentBookingIntegrationTest` on live MySQL 8.4) and `npm run build`.
