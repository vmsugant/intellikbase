# Running KBase API in Docker

## What this gives you

- **`Dockerfile`** — Builds a **Linux image** that contains your compiled app and a JVM. Anyone with Docker can run the same image without installing Java 21 or Maven on their machine (the image builds the JAR inside Docker the first time).
- **`docker-compose.yml`** — Starts **MySQL 8** and the **API** together, wires the DB URL for you, and waits until MySQL is healthy before starting the app (so Flyway and JPA do not race the database).

## How it works (short)

1. **`docker build`** reads the **`Dockerfile`**. The **build stage** uses a Maven image: copies `pom.xml` + `src`, runs **`mvn package`**, produces **`target/kbase-api-0.0.1-SNAPSHOT.jar`**. The **runtime stage** copies only that JAR into a small JRE image and sets **`java -jar app.jar`** as the entrypoint.
2. **`docker compose up`** builds/runs **two containers** on a private network. The API container reaches MySQL at hostname **`mysql`** (the service name). Your **`application.yml`** already reads **`KBASE_DB_*`** and **`KBASE_JWT_SECRET`** — Compose sets those env vars so the app does not need a separate `application-docker.yml` for this stack.
3. **Persistence:** MySQL data lives in the named volume **`kbase_mysql_data`** so restarts keep the database.

## What to send to another computer

Minimum to reproduce the **Compose** workflow:

- The **whole project** (or at least: **`Dockerfile`**, **`docker-compose.yml`**, **`.dockerignore`**, **`pom.xml`**, **`src/`**).

They install [Docker Desktop](https://docs.docker.com/desktop/) (or Docker Engine + Compose plugin), `cd` into the repo, and run:

```bash
docker compose up --build
```

API: **http://localhost:7070** · Swagger: **http://localhost:7070/swagger-ui.html**

MySQL is also published on **localhost:3306** for optional tools (DBeaver, CLI). Change or remove the `ports:` mapping under **`mysql`** if that collides with a local MySQL.

## Dockerfile-only (no Compose)

From repo root:

```bash
docker build -t kbase-api:local .
docker run --rm -p 7070:7070 \
  -e KBASE_DB_URL='jdbc:mysql://host.docker.internal:3306/kbase?createDatabaseIfNotExist=true&characterEncoding=UTF-8&serverTimezone=UTC' \
  -e KBASE_DB_USER=root \
  -e KBASE_DB_PASSWORD=yourpassword \
  -e KBASE_JWT_SECRET='0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef' \
  kbase-api:local
```

`host.docker.internal` reaches MySQL on the host from inside the container (Docker Desktop; Linux may need `--add-host`).

## Security note

**`docker-compose.yml` uses fixed dev passwords.** Treat it as **local/demo only**. For real deployments: secrets manager, strong root password, non-root DB user, TLS, and a real **`KBASE_JWT_SECRET`**.

## Troubleshooting

- **Port in use:** Change **`7070:7070`** or **`3306:3306`** in **`docker-compose.yml`** left-hand side.
- **First boot slow:** MySQL healthcheck may take up to a few minutes on a cold volume.
- **Rebuild after code changes:** `docker compose build --no-cache api` or `docker compose up --build`.
