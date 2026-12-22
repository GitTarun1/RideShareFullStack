# RideShare — Current Project Documentation

> Up-to-date technical snapshot reflecting the refactored backend, Vite frontend, Flyway schema, tests, Docker setup, and CI pipeline.

---

## 1. Project Overview

**RideShare** is a full-stack carpooling web application connecting drivers with spare seats to passengers looking to share travel costs along matching routes.

- **Architecture:** Decoupled monorepo
  - **Backend (`RideShare/`):** Java 21 + Spring Boot **4.1.4**, feature-packaged REST API, MySQL 8.4 + Flyway
  - **Frontend (`rideshare-frontend/`):** React **19** + **Vite 6** SPA, Bootstrap 5, Axios, React Router 7
- **Account Model:** Unified commuter model — every registered or Google-authenticated account receives `Role.USER` on the server and can both publish rides (driver) and book rides (passenger).

---

## 2. Tech Stack

### Backend (`RideShare/`)
| Technology | Version | Purpose |
|---|---|---|
| Java | `21` (LTS) | Runtime |
| Spring Boot | `4.1.4` | Web MVC, Security, Data JPA, Validation, Actuator |
| JJWT (`api`/`impl`/`jackson`) | `0.13.0` | HS256 JWT signing & verification (`verifyWith`/`signWith`) |
| Google API Client | `2.2.0` | Server-side Google ID token verification |
| Flyway (`spring-boot-starter-flyway` + `flyway-mysql`) | Managed | Versioned SQL migrations (`ddl-auto=validate`) |
| MySQL Connector/J | Managed | JDBC driver |
| springdoc-openapi-starter-webmvc-ui | `3.0.0` | OpenAPI 3 / Swagger UI (`/swagger-ui.html`) |
| JUnit 5 + Mockito + Testcontainers (`testcontainers-mysql`) | `2.0.5` | Unit tests + MySQL 8.4 integration test |

*Removed:* PostgreSQL driver, Lombok, legacy `LoginResponse`, `/users/test`, `System.out.println`.

### Frontend (`rideshare-frontend/`)
| Technology | Version | Purpose |
|---|---|---|
| React / React DOM | `^19.2.7` | UI |
| Vite / `@vitejs/plugin-react` | `^6.3.5` / `^4.3.4` | Dev server & production bundler (`dist/`) |
| React Router DOM | `^7.18.1` | SPA routing + `ProtectedRoute` + `404` catch-all |
| Axios | `^1.18.1` | API client with JWT injection & `401` interceptor |
| Bootstrap | `^5.3.8` | Grid, components, navbar collapse |
| `@react-oauth/google` | `^0.13.5` | Google Identity Services login |
| React Toastify | `^11.1.0` | Toast feedback |

*Removed:* Create React App (`react-scripts`), `web-vitals`, `App.css`, `logo.svg`, `reportWebVitals.js`, `App.test.js`, `setupTests.js`, CRA `public/` template files.

---

## 3. Architecture & Request Flow

```mermaid
flowchart LR
    Browser["User Browser"] -->|"SPA (dist/)"| Frontend["Frontend (Vercel / Nginx non-root)"]
    Browser -->|"Google ID Token"| Google["Google OAuth2"]
    Frontend -->|"REST + Bearer JWT"| Backend["Spring Boot 4.1.4 (non-root JRE 21)"]
    Backend -->|"JPA + Flyway (validate)"| MySQL["MySQL 8.4"]
```

---

## 4. Repository Structure

```text
RideShareFullStack/
├── .github/workflows/ci.yml           # Backend verify + frontend build CI
├── docker-compose.yml                 # MySQL 8.4 + backend + frontend
├── RideShare/
│   ├── Dockerfile                     # Multi-stage, non-root `app` user, healthcheck
│   ├── .env.example                   # Env var template
│   ├── pom.xml                        # Boot 4.1.4, JJWT 0.13.0, Flyway, springdoc, Testcontainers
│   └── src/
│       ├── main/java/com/projects/RideShare/
│       │   ├── RideShareApplication.java
│       │   ├── auth/                  # controller, dto, service (/auth/*)
│       │   ├── user/                  # controller, dto, entity, repository, service (/users/profile)
│       │   ├── ride/                  # controller, dto, entity, repository (+Specifications), service
│       │   ├── booking/               # controller, dto, entity (+BookingStatus), repository, service
│       │   ├── review/                # controller, dto, entity, repository, service
│       │   └── common/
│       │       ├── config/            # CorsConfig, DatabaseSeeder (@Profile("dev")), OpenApiConfig, PasswordConfig
│       │       ├── dto/               # ApiErrorResponse, PageResponse
│       │       ├── exception/         # BadRequest, Conflict, Forbidden, NotFound, Unauthorized, GlobalExceptionHandler
│       │       └── security/          # CustomUserDetailsService, JwtFilter, JwtService, SecurityConfig, handlers
│       ├── main/resources/
│       │   ├── application.properties
│       │   ├── application-dev.properties
│       │   ├── application-prod.properties
│       │   └── db/migration/V1__init_schema.sql
│       └── test/java/com/projects/RideShare/
│           ├── RideShareApplicationTests.java          # Testcontainers MySQL 8.4 + Flyway validate
│           ├── auth/service/AuthServiceTest.java
│           ├── booking/service/BookingServiceTest.java
│           ├── common/security/JwtServiceTest.java
│           └── ride/service/RideServiceTest.java
└── rideshare-frontend/
    ├── Dockerfile                     # Multi-stage Vite build + nginx-unprivileged
    ├── nginx.conf                     # SPA fallback + static cache headers
    ├── .env.example                   # VITE_* template
    ├── index.html                     # RideShare title & meta description
    ├── vite.config.js                 # Port 5173, outDir dist
    ├── package.json
    └── src/
        ├── main.jsx
        ├── App.jsx                    # Public, ProtectedRoute group, * -> NotFoundPage
        ├── index.css
        ├── components/
        │   ├── Navbar.jsx
        │   └── ProtectedRoute.jsx
        ├── services/
        │   └── api.js                 # VITE_API_BASE_URL, interceptors, formatDeparture()
        └── pages/
            ├── LandingPage.jsx        # Honest platform highlights (no fabricated stats)
            ├── LoginPage.jsx          # /auth/login, /auth/register, /auth/google-login
            ├── DashboardPage.jsx      # Paginated flexible search + booking
            ├── CreateRidePage.jsx     # LocalDateTime + BigDecimal validation
            ├── MyBookingsPage.jsx     # Passenger bookings + cancel
            ├── DriverBookingsPage.jsx # Accept, Reject, Complete, Cancel
            ├── ReviewsPage.jsx        # ID-based verified reviews
            ├── ProfilePage.jsx        # Profile + stats via /rides/mine & revieweeId
            └── NotFoundPage.jsx       # 404 page
```

---

## 5. REST API Reference

All endpoints except `/auth/*`, `/actuator/health/**`, and Swagger/OpenAPI docs require `Authorization: Bearer <JWT>`.

### Authentication (`/auth`)
| Method | Path | Request | Response |
|---|---|---|---|
| `POST` | `/auth/register` | `{ fullName, email, password }` | `201` `AuthResponse` (`token`, `tokenType`, `expiresInMs`, `user`) — assigns `Role.USER` server-side |
| `POST` | `/auth/login` | `{ email, password }` | `200` `AuthResponse` (returns unified `401 "Invalid email or password"`) |
| `POST` | `/auth/google-login` | `{ idToken }` | `200` `AuthResponse` |

### Users (`/users`)
| Method | Path | Description |
|---|---|---|
| `GET` | `/users/profile` | Current authenticated user's `UserProfileResponse` |

### Rides (`/rides`)
| Method | Path | Description |
|---|---|---|
| `POST` | `/rides` | Create ride (`@Valid RideRequest`, `201`) |
| `GET` | `/rides` | Paginated list/filter (`source`, `destination`, `date`, `minSeats`, `maxPrice`, `page`, `size`, `sort`) |
| `GET` | `/rides/search` | Same flexible search with pagination (`PageResponse<RideResponse>`) |
| `GET` | `/rides/mine` | Authenticated driver's rides (`PageResponse<RideResponse>`) |
| `GET` | `/rides/{id}` | Single ride details |
| `PUT` | `/rides/{id}` | Update ride (owner only, else `403`) |
| `DELETE` | `/rides/{id}` | Delete ride (`204`, owner only, else `403`) |

### Bookings (`/bookings`)
| Method | Path | Description |
|---|---|---|
| `POST` | `/bookings` | Create booking (`{ rideId, seatsBooked }`, `201`, pessimistic lock on ride row) |
| `GET` | `/bookings` | Passenger's bookings (`PageResponse<BookingResponse>`) |
| `GET` | `/bookings/driver` | Driver's incoming requests (`PageResponse<BookingResponse>`) |
| `PUT` | `/bookings/{id}/approve` | `PENDING → APPROVED` (driver only) |
| `PUT` | `/bookings/{id}/reject` | `PENDING → REJECTED` + restores seats (driver only) |
| `PUT` | `/bookings/{id}/cancel` | `PENDING/APPROVED → CANCELLED` + restores seats (passenger or driver) |
| `PUT` | `/bookings/{id}/complete` | `APPROVED → COMPLETED` (driver only) |

### Reviews (`/reviews`)
| Method | Path | Description |
|---|---|---|
| `POST` | `/reviews` | Create verified review (`{ revieweeId, rideId?, rating 1–5, comment }`, `201`; requires `APPROVED`/`COMPLETED` booking) |
| `GET` | `/reviews` | Paginated reviews (optional `revieweeId` filter) |
| `DELETE` | `/reviews/{id}` | Delete own review (`204`, author only) |

### Ops & Docs
- `GET /actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness`
- `GET /swagger-ui.html`, `/v3/api-docs`

### Error Format & Status Codes
Standardized JSON via `ApiErrorResponse` (`timestamp`, `status`, `error`, `message`, `path`, `fieldErrors`):
- `400` validation/bad request (`@Valid`, self-booking, self-review)
- `401` missing/invalid JWT or invalid credentials
- `403` ownership violation or unverified review attempt
- `404` resource not found
- `409` conflict (duplicate email, insufficient seats, duplicate active booking, invalid state transition, optimistic lock failure)

---

## 6. Database Schema (`V1__init_schema.sql`)

Normalized InnoDB schema (`utf8mb4_unicode_ci`) validated with `spring.jpa.hibernate.ddl-auto=validate`:

- **`users`**: `id`, `full_name`, `email` (unique), `password` (BCrypt), `role`, `created_at`, `updated_at`
- **`rides`**: `id`, `driver_id` (FK → `users`), `source`, `destination`, `available_seats`, `price_per_seat` (`DECIMAL(10,2)`), `vehicle_name`, `departure_time` (`DATETIME(6)`), `version` (`@Version`), timestamps + indexes on `(source, destination, departure_time)`, `driver_id`, `departure_time`
- **`bookings`**: `id`, `ride_id` (FK → `rides`), `passenger_id` (FK → `users`), `seats_booked`, `booking_status` (`PENDING`, `APPROVED`, `REJECTED`, `CANCELLED`, `COMPLETED`), `version` (`@Version`), timestamps + indexes on `(passenger_id, booking_status)`, `ride_id`
- **`reviews`**: `id`, `reviewer_id` (FK → `users`), `reviewee_id` (FK → `users`), `ride_id` (nullable FK → `rides`), `rating` (`CHECK BETWEEN 1 AND 5`), `comment`, `created_at` + indexes on `reviewee_id`, `reviewer_id`

**Concurrency & N+1:**
- Booking creation/seat restoration uses `LockModeType.PESSIMISTIC_WRITE` (`findByIdForUpdate`) plus `@Version` inside `@Transactional`.
- Repositories use `@EntityGraph` to avoid N+1 queries across rides, bookings, and reviews.

---

## 7. Security Model

- Stateless sessions (`SessionCreationPolicy.STATELESS`) with `JwtFilter` (JJWT `0.13.0`, HS256, secret required via `JWT_SECRET` ≥256-bit).
- Passwords hashed with BCrypt; password hashes and JPA entities are never serialized.
- Roles assigned strictly server-side (`Role.USER`).
- Ownership enforced server-side before every state-changing or deleting operation.
- Unified `"Invalid email or password"` error on failed login.
- `DatabaseSeeder` runs only under `@Profile("dev")` and skips seeding if users already exist.

---

## 8. Configuration & Environment Variables

### Backend (`RideShare/.env.example`)
| Variable | Required | Default | Notes |
|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | No | `dev` | Set `prod` in production |
| `SPRING_DATASOURCE_URL` | Yes in prod | dev localhost URL | MySQL JDBC URL |
| `SPRING_DATASOURCE_USERNAME` | Yes in prod | dev `root` | DB username |
| `SPRING_DATASOURCE_PASSWORD` | **Yes** | *(none)* | No fallback anywhere |
| `JWT_SECRET` | **Yes** | *(none)* | Base64 ≥256-bit key (`openssl rand -base64 32`) |
| `JWT_EXPIRATION_MS` | No | `86400000` | 24 hours |
| `CORS_ALLOWED_ORIGINS` | No | `http://localhost:5173` | Comma-separated origins |
| `GOOGLE_CLIENT_ID` | Optional | empty | Enables `/auth/google-login` |
| `SWAGGER_ENABLED` | No | `true` | Toggle Swagger UI |

**Profile behavior:**
- `dev`: `show-sql=true`, formatted SQL, health details `always`, `DatabaseSeeder` enabled.
- `prod`: `show-sql=false`, health details `never`, `INFO`/`WARN` logging, `ddl-auto=validate`.

### Frontend (`rideshare-frontend/.env.example`)
| Variable | Notes |
|---|---|
| `VITE_API_BASE_URL` | Backend base URL (replaces `REACT_APP_API_BASE_URL`) |
| `VITE_GOOGLE_CLIENT_ID` | Google OAuth client ID (replaces `REACT_APP_GOOGLE_CLIENT_ID`) |

---

## 9. Testing, Docker & CI

- **Local Verification:**
  - Frontend: `npm run build` (`vite build`) → **passed** (`dist/` built in 1.69s).
  - Backend: `.\mvnw.cmd -o -B test` (JDK 21) → **13/13 unit tests passed** (`AuthServiceTest`, `BookingServiceTest`, `JwtServiceTest`, `RideServiceTest`); `RideShareApplicationTests` (Testcontainers MySQL 8.4) skipped cleanly because Docker Desktop is not running locally.
- **Docker:**
  - `RideShare/Dockerfile`: multi-stage Maven build → `eclipse-temurin:21-jre-alpine`, non-root `app` user, `/actuator/health` healthcheck.
  - `rideshare-frontend/Dockerfile`: multi-stage Node 22 build → `nginxinc/nginx-unprivileged:1.27-alpine` with SPA fallback.
  - `docker-compose.yml`: wires MySQL 8.4 + backend + frontend with healthcheck dependencies and required env vars.
- **CI (`.github/workflows/ci.yml`):** Runs `./mvnw -B verify` (unit + Testcontainers) and `npm run build` on pushes/PRs to `main`.

---

## 10. Manual Follow-ups & Future Work

**Manual Deployment Steps**
1. Configure **Render** env vars: `SPRING_PROFILES_ACTIVE=prod`, DB credentials, fresh `JWT_SECRET`, `CORS_ALLOWED_ORIGINS`, `GOOGLE_CLIENT_ID`.
2. Update **Vercel**: rename `REACT_APP_*` → `VITE_*` and set Output Directory to `dist`.
3. Run `V1__init_schema.sql` against a fresh database (or migrate legacy rows before enabling `ddl-auto=validate`).
4. Run with Docker Desktop (or push to `main` for GitHub Actions) to execute `RideShareApplicationTests`.

**Future Enhancements**
- Login rate-limiting & refresh tokens.
- Automated frontend component/E2E tests.
- Driver profile / vehicle management and ride-level cancellation notifications.
