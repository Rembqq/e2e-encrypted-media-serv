# E2E Encrypted Backup Service

A web application for end-to-end encrypted file backup. Files are encrypted in the browser before upload — the server stores only ciphertext and never has access to file contents.

## Architecture

- **Frontend** — React + TypeScript + Vite + Web Crypto API
- **Backend** — Java 21 + Spring Boot 3
- **Database** — PostgreSQL 16 (metadata)
- **Storage** — S3-compatible object storage (MinIO locally, Backblaze B2 in production)
- **Auth** — JWT tokens

## How E2EE works

**Backup:**

    plaintext file
    → AES-GCM encrypt (browser, key)
    → encrypted blob
    → upload to server
    → stored in object storage

**Restore:**

    download encrypted blob
    → AES-GCM decrypt (browser, key)
    → original file

The server never sees the decryption key or plaintext.

## Quick Start

### Prerequisites

- Docker Desktop (Windows) or Docker Engine (Linux)
- Docker Compose v2
- Java 21
- Maven
- Node.js 18+

### Configuration

1. Create a `.env` file based on `.env.example`.
2. Configure the required environment variables.

### Run (Hybrid Development)

Start PostgreSQL, MinIO and Spring Boot:

**Windows (PowerShell):**

    .\dev-start-win-ps.bat

**Linux:**

    chmod +x dev-start-linux.sh
    ./dev-start-linux-bash.sh

Start the frontend separately:

    cd frontend
    npm install
    npm run dev

Open the application:

- Frontend: http://localhost:5173
- Backend: http://localhost:8080
- MinIO Console: http://localhost:9011

### Alternative: Fully Containerized Development

To run Spring Boot inside Docker as well:

    docker compose --profile docker-app up -d --build

The `docker-app` profile enables the Spring Boot container. Without it, Docker Compose starts infrastructure services only.

To stop containers:

    docker compose down

Database and MinIO data are persisted in Docker volumes.

## API Endpoints

### Auth

- `POST /api/v1/auth/register` — create account
- `POST /api/v1/auth/login` — get JWT token

### Blobs

- `POST /api/v1/blobs` — upload encrypted blob
- `GET /api/v1/blobs` — list user blobs
- `GET /api/v1/blobs/{id}` — download encrypted blob

### Snapshots

- `POST /api/v1/snapshots` — create snapshot
- `GET /api/v1/snapshots` — get snapshots
- `GET /api/v1/snapshots/{id}` — get snapshot with files
- `DELETE /api/v1/snapshots/{id}` — delete snapshot

## Environment Variables

See `.env.example` for the required configuration.

Main variables include:

- `POSTGRES_DB`
- `POSTGRES_USER`
- `POSTGRES_PASSWORD`
- `POSTGRES_PORT`
- `SPRING_PROFILES_ACTIVE`
- `SPRING_DATASOURCE_URL`
- `APP_PORT`
- `JWT_SECRET`
- `STORAGE_S3_ENDPOINT`
- `STORAGE_S3_REGION`
- `STORAGE_S3_BUCKET`
- `STORAGE_S3_ACCESS_KEY`
- `STORAGE_S3_SECRET_KEY`

Use separate configuration and secrets for development and production. Never commit actual secrets to Git.