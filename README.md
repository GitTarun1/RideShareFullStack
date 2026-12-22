# 🚗 RideShare — Full Stack Ride Sharing App

A full-stack carpooling web application built with **Java 21 + Spring Boot 4.1.4 + MySQL 8.4 + Flyway + React 19 + Vite 6**.

---

## 🛠️ Tech Stack

### Frontend (`rideshare-frontend/`)
- React 19 + Vite 6 (`dist/` output, dev server on port `3000`)
- React Router DOM 7 (with `ProtectedRoute` and `404` page)
- Bootstrap 5, Axios (JWT injection + `401` / `429` interceptors), React Toastify
- Google OAuth2 (`@react-oauth/google`)

### Backend (`RideShare/`)
- Java 21 + Spring Boot **4.1.4**
- Spring Security + JJWT **0.13.0** (HS256 stateless JWT)
- Spring Data JPA + Hibernate (`ddl-auto=validate`) + **Flyway** (`V1`, `V2`)
- Bucket4j **8.23.0** (configurable in-memory rate limiting on auth & booking endpoints)
- Spring Mail (`spring-boot-starter-mail`, async post-commit notifications, disabled by default)
- Google API Client (server-side ID token verification)
- springdoc OpenAPI / Swagger UI (`/swagger-ui.html`) + Actuator (`/actuator/health`)
- JUnit 5 + Mockito + Testcontainers MySQL 8.4

### Infrastructure & CI
- MySQL 8.4
- Multi-stage non-root Dockerfiles (backend + frontend Nginx) + `docker-compose.yml`
- GitHub Actions CI (`.github/workflows/ci.yml`: `./mvnw -B verify` + `npm run build`)

---

## 📁 Project Structure

```text
RideShareFullStack/
├── .github/workflows/ci.yml     # CI: backend verify (incl. Testcontainers) + frontend build
├── .env.example                 # Root env template for Docker Compose
├── docker-compose.yml           # MySQL 8.4 + backend (8080) + frontend (3000)
├── RideShare/                   # Spring Boot backend
│   ├── .env.example
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/main/resources/db/migration/
│       ├── V1__init_schema.sql
│       └── V2__add_ride_status_and_unique_review.sql
└── rideshare-frontend/          # React + Vite frontend
    ├── .env.example
    ├── Dockerfile
    ├── nginx.conf
    └── vite.config.js           # Dev server port 3000
```

---

## 🚀 Running Locally

### Option 1: Direct (IntelliJ / PowerShell)

1. **MySQL 8:** Ensure MySQL is running on `localhost:3306`.
2. **Backend (`http://localhost:8080`):**
   `spring.profiles.default` has been removed, so **you must explicitly set `SPRING_PROFILES_ACTIVE=dev` locally** (in IntelliJ Run Configuration → Environment variables, or in PowerShell).
   ```powershell
   cd RideShare
   $env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
   $env:SPRING_PROFILES_ACTIVE = "dev"
   $env:SPRING_DATASOURCE_PASSWORD = "your_mysql_password"
   $env:JWT_SECRET = "<your-base64-256-bit-secret>"
   .\mvnw.cmd spring-boot:run
   ```
   - Flyway runs `V1__init_schema.sql` and `V2__add_ride_status_and_unique_review.sql` automatically.
   - `DatabaseSeeder` (`@Profile("dev")`) seeds 4 accounts (password `Password123!`) when `users` is empty:
     `tarunk.chintalapudi@gmail.com`, `amit@example.com`, `priya@example.com`, `rohit@example.com`.
   - Swagger UI: `http://localhost:8080/swagger-ui.html`
   - Health check: `http://localhost:8080/actuator/health`

3. **Frontend (`http://localhost:3000`):**
   ```powershell
   cd rideshare-frontend
   Copy-Item .env.example .env
   npm install
   npm run dev
   ```

### Option 2: Docker Compose
```powershell
Copy-Item .env.example .env
# Edit .env with a real MySQL password and JWT_SECRET
docker compose up --build
```
- Frontend: `http://localhost:3000`
- Backend: `http://localhost:8080`

---

## ⚙️ Environment Variables

### Backend (Render / Docker Compose / Local)
| Variable | Required | Default | Description |
|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | **Yes** | *(none)* | `dev` locally, `prod` in production |
| `SPRING_DATASOURCE_URL` | Yes in prod | dev localhost URL | MySQL JDBC URL |
| `SPRING_DATASOURCE_USERNAME` | Yes in prod | dev `root` | DB username |
| `SPRING_DATASOURCE_PASSWORD` | **Yes** | *(none)* | DB password (no fallback) |
| `JWT_SECRET` | **Yes** | *(none)* | Base64 ≥256-bit key (`openssl rand -base64 32`) |
| `JWT_EXPIRATION_MS` | No | `86400000` | Token TTL in ms (24h) |
| `CORS_ALLOWED_ORIGINS` | No | `http://localhost:3000` | Comma-separated allowed origins |
| `GOOGLE_CLIENT_ID` | Optional | empty | Enables `/auth/google-login` |
| `SWAGGER_ENABLED` | No | `true` | Enable/disable Swagger UI |
| `RATE_LIMIT_ENABLED` | No | `true` | Toggle Bucket4j rate limiting |
| `RATE_LIMIT_AUTH_CAPACITY` | No | `10` | Max burst for auth POST endpoints |
| `RATE_LIMIT_AUTH_REFILL_TOKENS` | No | `10` | Refill tokens per period (auth) |
| `RATE_LIMIT_AUTH_REFILL_SECONDS` | No | `60` | Refill period in seconds (auth) |
| `RATE_LIMIT_BOOKING_CAPACITY` | No | `20` | Max burst for `POST /bookings` |
| `RATE_LIMIT_BOOKING_REFILL_TOKENS` | No | `20` | Refill tokens per period (booking) |
| `RATE_LIMIT_BOOKING_REFILL_SECONDS` | No | `60` | Refill period in seconds (booking) |
| `MAIL_ENABLED` | No | `false` | Enable async post-commit email notifications |
| `MAIL_FROM` | No | `noreply@rideshare.local` | Sender address |
| `MAIL_HOST` | If mail on | empty | SMTP host (e.g. `smtp.gmail.com`) |
| `MAIL_PORT` | No | `587` | SMTP port |
| `MAIL_USERNAME` | If mail on | empty | SMTP username |
| `MAIL_PASSWORD` | If mail on | empty | SMTP password / app password |
| `MAIL_SMTP_AUTH` | No | `true` | Enable SMTP auth |
| `MAIL_SMTP_STARTTLS` | No | `true` | Enable STARTTLS |

### Frontend (Vercel / Vite)
| Variable | Description |
|---|---|
| `VITE_API_BASE_URL` | Backend URL (e.g. `http://localhost:8080` or Render URL) |
| `VITE_GOOGLE_CLIENT_ID` | Google OAuth2 client ID |

---

## 🧪 Running Tests

```powershell
cd RideShare
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
.\mvnw.cmd verify
```
`ConcurrentBookingIntegrationTest` spins up a real **MySQL 8.4** container via Testcontainers and verifies that when 10 users request the last seat simultaneously, exactly 1 succeeds, 9 get `ConflictException`, and `available_seats == 0`. It runs unconditionally in CI (`.github/workflows/ci.yml`).
