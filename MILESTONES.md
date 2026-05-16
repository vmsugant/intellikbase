# KBase — Learning Spring Boot Task Tracker

Flip `- [ ]` → `- [x]` as you complete items; add **✅ [Verified]** when you have manually exercised or tested the behavior.  
**Roadmap:** **M1** ≈ Phases **1–6** · **M2** ≈ Phase **7** · **M3** ≈ Phase **8** · Phases **9–12** = extensions (see `~/.cursor/plans/kbase_ai_architecture_31b482e2.plan.md`).

**M1 close-out order (Phase 6):** (1) **Unit tests** for **articles** and **folders** → (2) **Containerization** (Docker / Compose, app + MySQL) → (3) **M1 — signed off** + **principal-engineer quiz** using [`learnings.md`](./learnings.md) as the syllabus (**2026-03-30 (Monday)** → *Post-M1 — principal engineer quiz*).

**Path to Kubernetes (must-know vs explore/break):** [`docs/learning-map-k8s.md`](./docs/learning-map-k8s.md) — also summarized under **2026-03-30** in [`learnings.md`](./learnings.md).

---

## PHASE 1 — Project initialization & configuration [x]

- [x] Understand **`@SpringBootApplication`** (entry point, component scan under `com.kbase`)
- [x] Maven **`pom.xml`** — Spring Boot 3.4, Web, Data JPA, Security, Validation, Flyway, MySQL, jjwt, Lombok, test H2
- [x] **`application.yml`** — datasource (MySQL), JPA **`ddl-auto: validate`**, **`open-in-view: false`**, Flyway, **`kbase.jwt.*`**
- [x] **Spring profiles** — **`application-test.yml`**: H2 in-memory, Flyway **disabled**, **`ddl-auto: create-drop`**; tests use **`@ActiveProfiles("test")`**
- [x] **Package structure** — `api` / `service` / `repository` / `model` / `security`
- [x] **Global exception handler** — `RestExceptionHandler` (`@RestControllerAdvice`) ✅ [Verified]
- [x] **Swagger / OpenAPI** (springdoc) — `springdoc-openapi-starter-webmvc-ui`; **`OpenApiConfig`** + JWT Bearer; **`/v3/api-docs`**, **`/swagger-ui/**`**; **`AuthController`** `@SecurityRequirements` for public auth routes ✅

---

## PHASE 2 — Core domain models [x]

- [x] **`User`** entity (+ email, password hash, timestamps)
- [x] **`Article`** entity (folder optional, content, audit FKs to `User`, tags via link table)
- [x] **`Folder`** entity (flat folders, audit FKs)
- [x] **`Tag`** + **`ArticleTag`** (link / dictionary pattern)
- [x] **JPA relationships** — `@ManyToOne`, cascades, `optional`, `@PrePersist` / `@PreUpdate` where used ✅
- [x] **Schema ownership** — Flyway migrations (`V1__*` …), not Hibernate **`ddl-auto: update`** in prod profile ✅ [Verified]

---

## PHASE 3 — Data access layer (repositories) [x]

- [x] **`UserRepository`**
- [x] **`ArticleRepository`** — lists by user, global list + **paged** global list, `findByIdAndCreatedBy_Id`
- [x] **`FolderRepository`**
- [x] **`TagRepository`**
- [x] **`ArticleTag`** access via **`Article`** mapping / repository as implemented

---

## PHASE 4 — KBase features (API slice) [x]

*Model → Repository → Service → Controller for articles, folders, tags.*

- [x] **Article CRUD** — create, read (by id + list), update, delete ✅ [Verified]
- [x] **Folder CRUD** — as implemented in `FolderController` / `FolderService` ✅ [Verified]
- [x] **Tags on articles** — resolve/attach tags on create/update ✅
- [x] **DTOs + validation** — request/response objects, Jakarta Validation on controllers
- [x] **Data seeder** for local dev — **`local`** profile + **`kbase.seed.*`** in **`application-local.yml`**; idempotent user/folder/article; **`LocalDevDataSeeder`** + **`LocalDevDataSeedService`** ✅

---

## PHASE 5 — Authentication & security [x]

- [x] **Spring Security** — `SecurityConfig` (`SecurityFilterChain`, CORS, stateless session)
- [x] **User → security bridge** — `UserPrincipal` implements `UserDetails`; load user in JWT filter
- [x] **Register / login APIs** — `AuthController` + `AuthService` (BCrypt)
- [x] **JWT utility** — `JwtService` (sign / parse, expiry)
- [x] **JWT filter** — `JwtAuthenticationFilter` (`OncePerRequestFilter`)
- [x] **401 JSON for unauthenticated** — `JsonAuthEntryPoint`
- [x] **Secure endpoints** — `permitAll` only auth routes + `/error`; **`/api/**`** authenticated ✅ [Verified]
- [x] **Current user helper** — `CurrentUserService` for principal / user id in services

---

## PHASE 6 — Advanced concepts & M1 polish [/]

- [x] **Audit / ownership** — `created_by` / `updated_by`; delete/update scoped to creator where implemented
- [x] **Global read vs owner writes** — list/index behavior as coded; stricter RBAC later
- [x] **Pagination** on article (or folder) lists — `Pageable` + `Page<DTO>`; `spring.data.web.pageable.max-page-size` ✅
- [x] **Unit tests (articles + folders)** — Mockito + `ArticleServiceTest` / `FolderServiceTest` (`FixedUserIdService` stub for `CurrentUserService`); `KbaseApplicationTests` unchanged ✅
- [x] **Containerization** — **`Dockerfile`** (multi-stage Maven → JRE), **`docker-compose.yml`** (MySQL 8 + API, healthcheck), **`.dockerignore`**, run book **[`docs/docker.md`](./docs/docker.md)** ✅
- [ ] **M1 — signed off** + **principal-engineer quiz** from **`learnings.md`** *(after containerization)*

---

## PHASE 7 — Search, feature flags & auth hardening (M2) [ ]

*From architecture plan — not started until M1 is signed off.*

- [ ] **Keyword search** — FULLTEXT or `LIKE` + API
- [ ] **`feature_flag`** table + service (gate future semantic / ML behavior)
- [ ] **Logout & token lifecycle** — §M2a in architecture plan (refresh, denylist, or documented client-only minimum)
- [ ] **Centralized logging** — evaluate options (structured logging, correlation IDs, logback/Log4j2 layout, observability stack); wire app-wide after M1; avoid ad-hoc loggers in handlers until then
- [ ] **Redis + hot-article caching** — Spring Data Redis (or Lettuce); **cache-aside** or read-through for **hot** reads (define criteria: e.g. frequently accessed articles, list/index hot paths); **TTL** + **invalidation** on article update/delete; MySQL remains source of truth

---

## PHASE 8 — Import baseline (M3) [ ]

- [ ] **`@Async`** / `TaskExecutor` + **`import_job`** entity + status flow
- [ ] **Batched MySQL upserts** — **no Kafka** in this milestone

---

## PHASE 9 — Redis beyond M2 (extension) [ ]

*M2 introduces Redis for **hot-article caching**; this phase is additional Redis-backed features.*

- [ ] **Rate limiting** — bucket / sliding window per IP or user
- [ ] **Pub/Sub or Streams** — notifications, job UX, activity *(as product needs)*
- [ ] **Further caching** — user metadata, computed search facets, etc. *(measure first)*

---

## PHASE 10 — Events & Kafka (extension) [ ]

- [ ] **Kafka** setup (local or Docker)
- [ ] **Producers** — domain events (e.g. article published) *after* M3 import is stable
- [ ] **Consumers** — secondary indexing, analytics, async side effects

---

## PHASE 11 — ML tier & semantic search (extension) [ ]

- [ ] **Vector / storage strategy** — decide when ML work starts (plan: not before Extension 4)
- [ ] **Python FastAPI** or external service — embeddings, semantic search *if/when product needs it*

---

## PHASE 12 — Testing, deployment & polish [ ]

- [ ] **Integration & security tests** — full API matrix
- [ ] **Docker / Docker Compose** — app + MySQL (+ Redis/Kafka if used); **Phase 6** may cover minimal M1 Compose first — extend here for fuller stacks; then **local Kubernetes** (see [`docs/learning-map-k8s.md`](./docs/learning-map-k8s.md))
- [ ] **CI** — build + tests on push
- [ ] **Final review** — boundaries, secrets, **`kbase.jwt.secret`** in prod

---

## Quick reference — product milestones (plan)

| Milestone | Summary |
|-----------|---------|
| **M1** | Spring Boot + MySQL + Flyway + **users** + **JWT** + Article/Folder/tags CRUD; stateless API; **unit tests** (articles/folders); **Compose**; then **quiz** |
| **M2** | Keyword search + **feature_flag** + **logout / token lifecycle** + **Redis hot-article cache** + centralized logging |
| **M3** | **Import** baseline (`@Async`, `import_job`, batches) — **no Kafka** |
| **Later** | Kafka, more Redis (rate limit, Pub/Sub), Docker, Python ML — **per plan** |
