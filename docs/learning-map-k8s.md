# Learning map: path to Kubernetes (KBase repo)

Repo: **`demo`** (`kbase-api`). This doc is the canonical copy; the same material appears under **2026-03-30** in [`learnings.md`](../learnings.md).

---

## Path to Kubernetes (aligned with this codebase)

| Stage | What it maps to in the repo | Why it matters |
|--------|-----------------------------|----------------|
| **1. Run CRUD + MySQL as today** | [`src/main/resources/application.yml`](../src/main/resources/application.yml), Flyway [`src/main/resources/db/migration/`](../src/main/resources/db/migration) | Baseline: **`KBASE_DB_*`**, **`ddl-auto: validate`**, migrations own schema. |
| **2. Understand test vs prod profile** | [`src/test/resources/application-test.yml`](../src/test/resources/application-test.yml), [`KbaseApplicationTests`](../src/test/java/com/kbase/KbaseApplicationTests.java) (`@ActiveProfiles("test")`) | Same app, **different wiring**: H2, Flyway off, `create-drop` — safe to experiment. |
| **3. Containerize** | *Not in repo yet* — add e.g. **`Dockerfile`** at repo root + `.dockerignore` | K8s runs **images**; env vars mirror `application.yml` (`KBASE_DB_URL`, `KBASE_JWT_SECRET`, …). |
| **4. Kubernetes manifests** | *Not in repo yet* — e.g. **`deploy/k8s/`** or **`k8s/`** | `Deployment` + `Service` for the image; DB URL points at a **Service** name (e.g. `mysql`) not `localhost`. |

There is **no `Dockerfile` in the repo yet**; the “explore” section separates **today’s repo** from **greenfield deploy files**.

---

## Things you need to know (before K8s is comfortable)

1. **Config → runtime** — How Spring resolves **`${KBASE_DB_URL:…}`** in `application.yml`. In K8s you set the same vars via `ConfigMap` / `Secret`, not by baking secrets into the image.

2. **DB connectivity from a container** — `localhost` inside a pod is **not** your laptop’s MySQL. You use a **Kubernetes Service DNS name** or run MySQL **in-cluster**. The JDBC default `jdbc:mysql://localhost:3306/...` is the line you change mentally for K8s.

3. **Flyway + `validate`** — With the MySQL profile, schema is **Flyway-owned**. Broken migrations or DB drift show up as startup failures; good to internalize before orchestration restarts.

4. **Security chain** — `SecurityConfig` → `JwtAuthenticationFilter` → `CurrentUserService`. Trace **one authenticated request** end to end.

5. **JWT env** — `KBASE_JWT_SECRET` / `KBASE_JWT_EXPIRATION_MS` in `application.yml`. In K8s, inject secrets; weak or missing secrets are a real failure mode.

---

## Things you can explore and break (low risk / reversible)

| Area | Where | What to try |
|------|--------|-------------|
| **Test profile only** | `application-test.yml` + tests | Break H2 URL, toggle settings; **does not affect** MySQL dev runs unless you change the active profile. |
| **Auth behavior** | `SecurityConfig`, `JwtAuthenticationFilter`, `JsonAuthEntryPoint` | Temporarily widen/narrow `permitAll`, send bad/missing Bearer tokens, watch **401** JSON. |
| **JWT expiry** | `kbase.jwt.expiration-ms` / `KBASE_JWT_EXPIRATION_MS` | Set very short locally; see **401** after expiry. |
| **Service rules** | `ArticleService`, `FolderService`, `AuthService` | Exercise owner paths via API; see how **created_by** checks behave. |
| **Flyway (careful)** | New file under `db/migration` | Learn ordering and **`validate`** on a **throwaway** DB only. |

---

## Explore carefully (can ruin a dev DB or secrets)

| Area | Risk | Mitigation |
|------|------|------------|
| **Flyway `V*.sql` on real MySQL** | Wrong SQL can corrupt schema or fail `validate` | Copy DB, dedicated local DB, or test profile first. |
| **`KBASE_JWT_SECRET` in shared env** | Invalidates tokens or leaks security | Local-only values; never commit real production secrets. |

---

## Greenfield “break zones” (once you add files)

- **`Dockerfile`** — Wrong JAR path or entrypoint; container exits → read logs (`docker logs` / `kubectl logs`).
- **`Deployment` YAML** — Wrong image name or missing env → CrashLoopBackOff.
- **Service selectors** — Traffic not reaching pods → connection refused after `port-forward`.

---

## Ties to other repo docs

- **[`MILESTONES.md`](../MILESTONES.md)** — Phases **1–6** are the app foundation; **Phase 12** mentions Docker; K8s follows naturally once a **Dockerfile** exists.
- **Architecture plan** — `~/.cursor/plans/kbase_ai_architecture_31b482e2.plan.md` — local Kubernetes section when added.

---

*After experiments: add a one-line lesson to `learnings.md` (e.g. “pod localhost vs Service DNS”).*
