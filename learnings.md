# Learnings & questions journal

Central log of **what you worked on** and **Q&A** from building KBase. Add new **## dates** at the top (newest first) or under the same day as you go.

**Format:** Same day can mix a **quick table** (scan-friendly) with **longer write-ups** under `###` headings when a topic deserves more than a one-liner. Prefer detail when explaining behavior you’ll need to justify to an architect or teach someone else.

**Milestone checklists:** maintain **`MILESTONES.md`** — phased task tracker (Xweet-style **PHASE 1–12** + roadmap **M1–M3** table). Flip `- [ ]` → `- [x]` as you complete items. When **M1 — signed off** (Phase 6) is checked there, run the **principal-engineer quiz** (see Monday 2026-03-30 section below).

---

## 2026-05-06 (Wednesday)

### Work done

- **Kafka integration (extension milestone):** Added Kafka to the stack — `spring-kafka` dep, KRaft broker in `docker-compose.yml` (no Zookeeper), `KafkaTopicConfig` + `ArticleEventProducer` + `ArticleEventConsumer` + `ArticleDeletedEvent` record. `ArticleService.delete()` now publishes to `article-events` topic after DB delete; consumer logs an audit entry. Test profile excludes `KafkaAutoConfiguration`.
- **Java `record` type:** Used for `ArticleDeletedEvent` — compiler generates constructor, getters (no `get` prefix), `equals`, `hashCode`, `toString`; fields are `final` / immutable. Right choice for event payloads and value objects. Cannot be used for JPA `@Entity` (Hibernate needs mutable state + no-arg constructor).
- **KRaft vs Zookeeper:** Kafka 3.3+ manages its own cluster metadata via Raft consensus — no external Zookeeper service needed. `KAFKA_PROCESS_ROLES: broker,controller` runs both roles in one container for local dev. `CLUSTER_ID` must be a pre-generated UUID (KRaft requires it; Zookeeper used to generate it dynamically).
- **Broker vs bootstrap-server:** Same thing from different angles — broker is the Kafka server process; bootstrap-server is the `host:port` address a client uses to make the initial connection and discover the cluster topology.

### Kafka topic creation — three approaches

| Approach | How | When to use |
|---|---|---|
| **`NewTopic` bean** (`KafkaTopicConfig`) | `KafkaAdmin` calls the Admin API at startup; creates topic if missing | **Production default** — explicit, controlled, versioned in code; pair with `auto.create.topics.enable=false` on broker |
| **Broker auto-create** (`KAFKA_AUTO_CREATE_TOPICS_ENABLE=true`) | Kafka creates the topic the first time a producer/consumer references it | **Local dev only** — convenient but dangerous in prod (typos silently create ghost topics) |
| **YAML declaration** | Not natively supported by Spring Kafka | N/A — always need a `@Bean` if you want programmatic creation |

**Why we keep the `NewTopic` bean even with auto-create enabled locally:** it builds the production-correct habit. In prod, `auto.create.topics.enable=false` and all topics are declared explicitly as beans — intent is clear, no surprises.

### `@Bean NewTopic` — how it works

`KafkaAdmin` is auto-configured by Spring Boot when `spring-kafka` is on the classpath. At startup it scans the `ApplicationContext` for any `NewTopic` or `NewTopics` beans and calls `AdminClient.createTopics()` for each. If the topic already exists with compatible settings, it's a no-op. If settings conflict (e.g. wrong partition count), it logs a warning but does not fail startup by default.

### Two Kafka listeners on the same topic — consumer groups

- **Same `group-id`** → messages are load-balanced across all instances in that group. Each message processed by exactly one consumer. Use for work queues / task distribution.
- **Different `group-id`** → every group gets every message independently. Use when two separate systems (e.g. search indexer + audit logger) both need to react to the same event.

### `ArticleDeletedEvent` — why `record` not plain class

`record` auto-generates constructor, `articleId()` / `articleTitle()` / etc. getters (no `get` prefix), `equals`, `hashCode`, `toString`. Fields are `final` — immutable after construction. Correct for event payloads: once an event is captured it must not be mutable. Plain class with setters would require ~40 lines of boilerplate for the same result and allows accidental mutation.

**Cannot use `record` for:** JPA `@Entity` (Hibernate requires mutable fields + no-arg constructor), or any class where field values need to change after construction.

---

## 2026-04-03 (Friday)

### Work done

- Added **`spring-boot-devtools`** (`runtime`, `optional`) — classpath changes trigger **fast restart** during local dev; not packaged as a transitive dependency for consumers of **`kbase-api`**. **`application.yml`:** `spring.devtools.restart.enabled`, **`livereload.enabled: false`** for REST-only (optional); **`additional-exclude`** documented for noisy paths.
- **`pom.xml`:** **`java.version` 21**; **`lombok.version` 1.18.44** (override BOM) to fix **`ExceptionInInitializerError` / `TypeTag :: UNKNOWN`** with the JDK’s **`javac`**; explicit **`maven-compiler-plugin`** **`annotationProcessorPaths`** for Lombok so CLI builds generate getters/`@RequiredArgsConstructor`.
- **`application.yml`:** JDBC **`characterEncoding=UTF-8`** (Java charset name), not **`utf8mb4`** — avoids *Unsupported character encoding 'utf8mb4'*; datasource defaults **`root`** + empty password via **`${KBASE_DB_PASSWORD:}`**.
- **`RestExceptionHandler`:** fine-grained JSON for **`NoHandlerFoundException`** / **`NoResourceFoundException`** (404), **`ResponseStatusException`**, **`RuntimeException`** (500); **`spring.mvc.throw-exception-if-no-handler-found: true`** so unmapped routes throw into MVC advice. Removed per-handler **SLF4J** pending a centralized logging approach.
- **M2 planning:** **MILESTONES.md** Phase 7 + architecture plan **§M2b** + todo **`milestone-m2-logging`** — centralized logging (structured logs, correlation IDs, etc.) after options review.
- **OpenAPI / Swagger UI:** **`springdoc-openapi-starter-webmvc-ui`** (`springdoc.version` **2.8.5**); **`OpenApiConfig`** — global **HTTP Bearer (JWT)** + **`AuthController`** **`@SecurityRequirements`** (empty) so register/login work without Authorize; **`SecurityConfig`** **`permitAll`** for **`/v3/api-docs/**`** and **`/swagger-ui/**`**; **`application.yml`** **`springdoc.*`** (UI path, sorters).
- **Local dev seed + profiles:** **`application-local.yml`** (`spring.profiles.active=local`) — **`kbase.seed.enabled`** + **`demo-email` / `demo-password`**; **`LocalDevDataSeeder`** + **`LocalDevDataSeedService`** (insert-if-not-exists user/folder/article + tags); **`application-prod.yml`** (`prod`) forces **`kbase.seed.enabled: false`**; base **`application.yml`** documents profiles; **`KbaseSeedProperties`** + **`@EnableConfigurationProperties`** on **`KbaseApplication`**.
- **Pagination (M1):** **`GET /api/articles`** and **`GET /api/folders`** return **`Page<ArticleResponseDTO>`** / **`Page<FolderResponseDTO>`** (JSON **`content`** + metadata, not a bare array). Controllers take **`Pageable`** with **`@PageableDefault(size = 20)`** — articles default **`sort=updatedAt,desc`**, folders **`sort=name,asc`**. Repositories: **`Page<…> findAllByOrderBy…(Pageable)`**. **`application.yml`:** **`spring.data.web.pageable.default-page-size`**, **`max-page-size: 100`**, **`one-indexed-parameters: false`**.
- **Service unit tests (articles + folders):** **`ArticleServiceTest`** / **`FolderServiceTest`** — see **`### Article and folder service unit tests`** below.
- **Containerization (M1):** **`Dockerfile`**, **`docker-compose.yml`**, **`.dockerignore`** — overview in **`### Docker & Compose`**; **`Dockerfile`** in **`### Dockerfile: what each instruction does`**; **`docker-compose.yml`** blocks in **`### docker-compose.yml: what each block does`**; new-machine prerequisites in **`### Docker Compose: prerequisites on a new computer`**. Operator guide: **`docs/docker.md`**.

### Docker & Compose (M1): what you ship and how it runs

**Idea:** A **container** is an isolated process with its own filesystem and ports; a **Dockerfile** is the recipe to build that filesystem from your sources. **Compose** is a small YAML file that builds/runs **several** containers (here: database + API) on one virtual network and injects **environment variables** so the Spring Boot app finds MySQL at hostname **`mysql`** without editing YAML per machine.

**Sharing with others:** Send the **repo** (or minimally **`Dockerfile`**, **`docker-compose.yml`**, **`.dockerignore`**, **`pom.xml`**, **`src/`**). **`docker-compose.yml` alone is not enough** — the **`api`** service uses **`build: .`**, so Compose must run from a folder that contains the **Dockerfile** and sources; otherwise the image cannot build.

**Caveats:** Compose file passwords are **dev-only**. **`docker`** was not available in the agent sandbox — run **`docker build`** / **`docker compose`** locally to verify.

### Docker Compose: prerequisites on a new computer (“only Docker”)

**What “only Docker” really means:** They need **Docker with the Compose plugin** (**`docker compose`**, not only legacy **`docker-compose`** unless installed). **Docker Desktop** (Mac/Windows) includes this; on Linux it is often **`docker-ce` + `docker-compose-plugin`**.

**What they do *not* need on the host:** **JDK 21**, **Maven**, or **MySQL** — those run inside containers (Maven only in the **build** stage of the **`Dockerfile`**).

**What they *do* need besides the repo files:**

| Prerequisite | Why |
|--------------|-----|
| **Internet (first `up --build`)** | Pull **`mysql:8.0`**, base images for the **`Dockerfile`**, and Maven dependencies during **`mvn package`** inside the build. A fully **offline** first build usually **fails**. |
| **Free ports** | **`7070`** (API) and published **`3306`** (MySQL) must not be in use by another process, or change the **left** side of **`ports:`** in **`docker-compose.yml`**. |
| **Reasonable disk / RAM** | Images + named volume for MySQL data. |

**Swagger / OpenAPI:** Same Spring Boot app as local dev — **springdoc** stays enabled; UI at **`http://localhost:7070/swagger-ui.html`** (and **`/v3/api-docs`**) unless a future profile disables it. JWT routes still need **Authorize** after register/login.

### Dockerfile: what each instruction does (repo root **`Dockerfile`**)

**Role:** A **Dockerfile** is a script Docker runs on **`docker build`**. Each instruction adds a **layer** to an **image** (filesystem + defaults). From that image you start **containers** — isolated processes with that filesystem. It does **not** affect Git; that is **`.gitignore`**. It does **not** list what Compose starts; that is **`docker-compose.yml`**.

**Multi-stage (why two `FROM`):** First stage compiles with **Maven** (heavy). Second stage copies **only the fat JAR** into a **JRE-only** image so the final image is smaller and does not ship Maven or compiler tooling.

| Instruction | Meaning in our **`Dockerfile`** |
|---------------|----------------------------------|
| **`FROM maven:… AS build`** | Base image: Java 21 + Maven. Name this stage **`build`** for later **`COPY --from=build`**. |
| **`WORKDIR /app`** | Run subsequent commands in **`/app`** inside the container. |
| **`COPY pom.xml` / `COPY src`** | Put project files into the build context (subject to **`.dockerignore`**). |
| **`RUN mvn … package -DskipTests`** | Produce **`target/kbase-api-0.0.1-SNAPSHOT.jar`**. |
| **`FROM eclipse-temurin:21-jre-jammy`** | **New final image** — only the JRE. The Maven stage is dropped except for copied artifacts. |
| **`groupadd` / `useradd` / `chown` / `USER kbase:kbase`** | Run **`java -jar`** as a non-root user **`kbase`**. |
| **`COPY --from=build …/app.jar`** | Copy the built JAR from the **`build`** stage into this image. |
| **`EXPOSE 7070`** | **Documents** the app’s HTTP port for operators and Compose; does not publish the port by itself (**`-p`** / Compose **`ports:`** does). |
| **`ENV JAVA_OPTS=""`** | Optional JVM flags from **`docker run -e JAVA_OPTS=...`** without editing the Dockerfile. |
| **`ENTRYPOINT … java … -jar …`** | Default process when the container starts: run Spring Boot’s executable JAR. |

### `docker-compose.yml`: what each block does (repo root)

**Role:** **`docker compose`** reads this file. It defines **named services** (containers to run), how they **build or pull** images, which **ports** to publish to the host, **environment variables**, **disk volumes**, and **startup order**. One **`docker compose up`** brings up the whole stack on a **default project network** where **service names act as DNS hostnames** (the API uses **`mysql`** in **`KBASE_DB_URL`**).

**Not the same as:** **`Dockerfile`** (build one app image) or **`.dockerignore`** (build context). Compose **orchestrates** one or more containers that already have or will get images.

| Block | Meaning in our **`docker-compose.yml`** |
|-------|------------------------------------------|
| **`services:`** | Declares the stack’s containers. |
| **`mysql:`** | Service name (and **DNS name** **`mysql`** on the Compose network). |
| **`image: mysql:8.0`** | Pull the official MySQL 8 image; no **`build:`** here. |
| **`environment:`** | **`MYSQL_ROOT_PASSWORD`** / **`MYSQL_DATABASE`** — official MySQL image variables; creates DB **`kbase`**. |
| **`ports: "3306:3306"`** | Map host **3306** → container **3306** so tools on your laptop can reach MySQL (optional; remove if it clashes with a local MySQL). |
| **`volumes: kbase_mysql_data:`** | **Named volume** — data survives **`compose down`** without **`-v`**; stored under Docker’s area, not in the repo. |
| **`command:`** | Extra **`mysqld`** args: **utf8mb4** server charset (matches app expectations). |
| **`healthcheck:`** | **`mysqladmin ping`** on a schedule; marks service **healthy** when MySQL accepts connections. **`depends_on`** can wait on this so the API does not start before DB is up. |
| **`api:`** | Second service: the Spring Boot app. |
| **`build: .`** | Build image from **`Dockerfile`** in the repo root (same context as **`.dockerignore`**). |
| **`ports: "7070:7070"`** | Host **7070** → app **7070** (**`SERVER_PORT`**). |
| **`environment:`** | Overrides **`application.yml`** via **`KBASE_DB_*`**, **`KBASE_JWT_SECRET`**, **`SERVER_PORT`**. JDBC host **`mysql`** is the **MySQL service name**. **`SPRING_DEVTOOLS_RESTART_ENABLED=false`** avoids DevTools restart behavior in a container. |
| **`depends_on:` … `condition: service_healthy`** | Start **`api`** only after **`mysql`** passes its **healthcheck** (reduces Flyway/JPA “connection refused” races). |
| Top-level **`volumes:`** / **`kbase_mysql_data`** | Declares the named volume referenced by the **`mysql`** service. |

**Typical command:** **`docker compose up --build`** from the directory that contains **`docker-compose.yml`**.

### Article and folder service unit tests (`ArticleServiceTest`, `FolderServiceTest`)

**Purpose:** Exercise **`ArticleService`** and **`FolderService`** **without** starting Spring Boot, Tomcat, or a database. You get fast feedback on **ownership rules**, **pagination mapping**, **tag resolution**, **folder delete conflict**, and **HTTP status** on errors — the same logic the controllers call.

**Where:** `src/test/java/com/kbase/service/ArticleServiceTest.java` and **`FolderServiceTest.java`**. **`KbaseApplicationTests`** stays a one-line **`contextLoads`** smoke test under **`@SpringBootTest`** + **`@ActiveProfiles("test")`**; it does not replace focused service tests.

**Stack:** JUnit 5, **`@ExtendWith(MockitoExtension.class)`**, **`@Mock`** on JPA repositories, **AssertJ** for fluent assertions. Services are **not** **`@InjectMocks`** here: they are **`new ArticleService(...)`** / **`new FolderService(...)`** in **`@BeforeEach`** so the last constructor arg can be a **real** **`FixedUserIdService`** (see below), not a Mockito proxy.

**Stubbing `CurrentUserService` instead of mocking it:** On some **JDKs** (e.g. **25**), Mockito’s **inline** mock maker fails on **`CurrentUserService`** (*Could not modify all classes* / Byte Buddy agent). Fix: a **test-only** inner class **`FixedUserIdService extends CurrentUserService`** overrides **`requireUserId()`** to return a fixed user id (**`1L`**). No agent, no mock — production **`CurrentUserService`** is unchanged. If **`requireUserId()`** ever grows real logic, keep the stub aligned or switch to an interface + fake when Mockito support improves.

**Entities without JPA:** Private helpers build **`User`**, **`Article`**, **`Folder`**. Many **`id`** / timestamp fields are **`@Setter(AccessLevel.NONE)`** on entities, so tests use **`ReflectionTestUtils.setField(entity, "id", …)`** (and **`createdAt` / `updatedAt`**) so **`toResponse(...)`** does not see nulls.

**Mocking `save`:** **`when(repo.save(any())).thenAnswer(inv -> { … return entity; })`** simulates persistence: first **`save`** on **`Article`** can assign a synthetic **`id`** and stamp **`createdAt` / `updatedAt`**, matching the service’s **two** **`save`** calls on create (body first, then tag links). **`TagRepository.save`** is similar when testing new tag names.

**`ArticleServiceTest` scenarios (by name):** **`index_mapsPage`** — **`PageImpl`** through **`Page.map`**. **`get_returnsDtoWhenFound`** / **`get_throws404WhenMissing`**. **`create_…`** — title trim, no folder/tags, missing user → **404**, folder attached, folder not owned → **404**, new tag creates **`Tag`**. **`update_…`** — not owner → **404**, happy path mutates entity and verifies **`save`**. **`delete_…`** — not owner → **404**, success verifies **`delete`**.

**`FolderServiceTest` scenarios:** **`list_mapsPage`**, **`get`** 200/404, **`create`** trim + missing user, **`update`** 404 not owner + rename success, **`delete`** **409** when **`countByFolder_Id` > 0**, delete when empty, **404** when folder not owned.

**Error assertions:** **`assertThatThrownBy(() -> …).isInstanceOf(ResponseStatusException.class).hasFieldOrPropertyWithValue("statusCode", HttpStatus.NOT_FOUND)`** (or **`CONFLICT`** for folder-with-articles).

**Run:** **`mvn test`** from the project root, or run a single test class in the IDE.

### Pagination: Spring Data **`Page`** + MVC **`Pageable`**

**Flow:** The client sends **`?page=0&size=20&sort=updatedAt,desc`** (Spring Data’s **0-based** **`page`** by default). **`PageableHandlerMethodArgumentResolver`** builds a **`Pageable`**, the repository runs a **single** count + data query (for **`Page`**), and the service maps **`Page<Entity>` → `Page<DTO>`** via **`page.map(this::toResponse)`** so mapping logic stays in one place.

**Defaults vs overrides:** **`@PageableDefault`** on the controller method supplies **`size`** and **`sort`** when the client omits them. Explicit query params override defaults. **`spring.data.web.pageable.max-page-size`** caps **`size`** so a typo cannot request millions of rows.

**API shape change:** List endpoints used to return a **JSON array**; they now return a **`Page`** object (**`content`**, **`totalElements`**, **`totalPages`**, **`number`**, **`size`**, **`first`**, **`last`**, etc.). Clients that assumed a top-level array must read **`content`**.

**Scope:** Index/list queries remain **global** (all articles / all folders), matching pre-pagination behavior; per-user list variants already exist on repositories for a future RBAC tightening.

### `KbaseSeedProperties`: `@ConfigurationProperties` vs many `@Value`

**What it is:** **`KbaseSeedProperties`** is a **`@ConfigurationProperties(prefix = "kbase.seed")`** bean: every **`kbase.seed.*`** key in YAML (with **relaxed binding**, e.g. **`demo-email`** → **`demoEmail`**) binds onto **one** type-safe object after the context starts.

**Why we did not use a handful of `@Value("${kbase.seed.foo}")` fields on the seeder:**

| Concern | **`@ConfigurationProperties`** | **Many `@Value`** |
|--------|----------------------------------|-------------------|
| **Growing config** | Add a field + default on the class; seeder only injects **one** dependency. | Each new key ⇒ another **`@Value`** (or constructor arg) on the runner/service — noisy and easy to mistype paths. |
| **Defaults** | Field initializers + YAML overrides stay **co-located** under the prefix. | Defaults are long SpEL strings **`@Value("${x:default}")`** repeated everywhere. |
| **Binding rules** | Boot maps lists, durations, sizes consistently under the prefix. | **`@Value`** is string-first; complex types need more SpEL. |
| **Validation** | Optional next step: **`@Validated`** + **`@NotBlank`** on the properties class. | Validation scatters across injection sites. |
| **Tests** | Mock or instantiate **`KbaseSeedProperties`** without parsing property names. | More fields to stub per test class. |

**When `@Value` is still appropriate:** one-off flags (e.g. a single feature toggle) where a **properties class** would be overkill.

### `@EnableConfigurationProperties(KbaseSeedProperties.class)` on **`KbaseApplication`**

**What it does:** Tells Spring Boot to **register `KbaseSeedProperties` as a bean** and **bind** all **`Environment`** entries (YAML, env vars, CLI args) whose keys match **`kbase.seed.*`** onto that object’s fields **after** the environment is ready.

**Why it’s on the main class:** `KbaseApplication` is already the **`@SpringBootApplication`** entry point; listing types there is an obvious place to say “these **`@ConfigurationProperties`** classes are official beans.”

**Why `KbaseSeedProperties` does not use `@Component`:** **`@ConfigurationProperties`** alone does **not** always register the type as a bean—Spring needs an explicit **registration** path. Options are equivalent in effect:

- **`@EnableConfigurationProperties(KbaseSeedProperties.class)`** (what we use), or  
- **`@ConfigurationPropertiesScan`** on the app or a **`@Configuration`** class, or  
- **`@Component`** (or **`@Configuration`**) **on** **`KbaseSeedProperties`** itself.

Without **some** registration, **`LocalDevDataSeedService`** could not **inject `KbaseSeedProperties`** via constructor injection.

### `LocalDevDataSeeder`: **`ApplicationRunner`**, “once on startup”, and **`@Order`**

**Why `run` runs once:** The class implements **`ApplicationRunner`**. During **`SpringApplication.run`**, after the **`ApplicationContext`** is refreshed, Spring Boot collects **every bean** that implements **`ApplicationRunner`** and calls **`run(ApplicationArguments)`** **once per bean** for that context lifecycle. You do not implement a separate “call me once” flag—that **is** Boot’s contract for this interface (same idea for **`CommandLineRunner`**).

**What actually gates execution:** **`@Component`** makes **`LocalDevDataSeeder`** a discoverable bean. **`@Profile("local")`** and **`@ConditionalOnProperty(prefix = "kbase.seed", name = "enabled", havingValue = "true")`** decide **whether the bean exists**; if the profile or property fails, there is **no** runner bean, so **`run`** is never called.

**Not “once forever”:** Each **JVM / process start** runs **`run`** again when the bean is present. In **tests**, each **`ApplicationContext`** that loads this bean can trigger **`run`** again unless you use a different profile or **`kbase.seed.enabled: false`**.

**`@Order(1_000)`:** Only affects **order among multiple** **`ApplicationRunner`** (or **`CommandLineRunner`**) beans. Spring’s usual rule: **lower** order values run **earlier**, **higher** values **later**. **`1_000`** is the integer **1000** (underscore for readability)—a mid value so other runners can use **smaller** orders if they must run before seeding.

### ELI5: What is a Spring **bean**?

Imagine Spring keeps a **toy box** of useful objects your app needs (database helpers, password encoder, your **`AuthService`**, config like **`KbaseSeedProperties`**, etc.). When the app starts, Spring **builds** those objects once (usually **one shared copy each**) and puts them in the box.

A **bean** is **one of those objects in the box**, with a **name / type** so Spring knows how to find it. When your **`ArticleController`** says it needs an **`ArticleService`**, Spring reaches into the box and hands it **the same shared `ArticleService` instance** everyone else gets—so you are not constantly `new`-ing services yourself.

**Slightly less “5”:** a bean is an object **managed by the Spring IoC container**, created from classes annotated (or registered) with things like **`@Component`**, **`@Service`**, **`@Configuration` + `@Bean`**, **`@ConfigurationProperties`**, etc.—with **injection** wiring dependencies for you.

### Questions & answers (short)

| Topic | Takeaway |
|--------|-----------|
| **`@ExceptionHandler`** | Can list **multiple** exception types: `@ExceptionHandler({ A.class, B.class })` when one body fits all. |
| **Framework `/error` vs `@RestControllerAdvice`** | `/error` is Boot’s dispatch; advice handles exceptions from the **DispatcherServlet** path when actually thrown (e.g. after **`throw-exception-if-no-handler-found`**). Still understand negotiation/converters for anything that never reaches advice. |
| **Markdown task lists** | `- [x]` / `- [ ]` are **GFM**; editor preview may show bullets unless the preview supports task lists (e.g. Markdown All in One). |
| **DevTools / prod** | Optional dep + not on prod classpath by default; restart on compile, not full JVM hot-swap for every change. |

### Fine-tuning Swagger UI (springdoc)

**Same process as the API** — one Spring Boot app serves REST + OpenAPI; tuning is mostly **`application.yml`**, the **`OpenAPI`** bean, optional **customizer** beans, and **annotations**.

1. **`springdoc.swagger-ui.*`** — UX knobs: **`path`**, **`operationsSorter`** / **`tagsSorter`**, **`tryItOutEnabled`**, **`filter`** (search), **`display-request-duration`**, **`persist-authorization`** (keep JWT in browser after refresh — dev-only caution on shared machines), **`syntaxHighlight`**, **`disable-swagger-default-url`**. See springdoc docs for the full property list for your version.

2. **`springdoc.api-docs.*`** — e.g. **`path`** (`/v3/api-docs`), **`groups.enabled`** for multiple **`GroupedOpenApi`** beans (split public vs internal docs).

3. **`OpenApiConfig` / `OpenAPI` bean** — **`servers`** (localhost vs staging so Try it out hits the right host), **`Info`** contact/license, shared **`components.schemas`** / examples.

4. **`OpenApiCustomizer` / `OperationCustomizer`** — programmatic changes after scan: global responses, hide paths, default tags — without touching every controller.

5. **Annotations** — **`@Tag`**, **`@Operation`**, **`@Parameter`**, **`@Schema`** (examples, required), **`@ApiResponses`** for non-200 bodies; springdoc merges with inferred MVC metadata.

6. **Profiles** — put aggressive UI options (**`persist-authorization`**, wide CORS) only on **`local`/`dev`**; disable or protect Swagger in **prod**.

**Order of attack:** YAML UI properties first → **`@Operation` / `@Schema`** where the UI is vague → **`OpenApiCustomizer`** for one-off global behavior.

---

## 2026-03-30 (Monday)

### Work done

- _(Add bullets here when you ship code or reading for this day.)_
- Reviewed / clarified JPA mapping on **`Article`** (`@ManyToOne(optional = false)` on **`createdBy`** / **`updatedBy`**).
- Clarified **`Instant`** for audit columns (`created_at` / `updated_at`) and how timestamps move through DB → JPA → JSON → UI.
- Documented **`Article.articleTags`**: link rows, **`CascadeType.ALL`**, and **`orphanRemoval`**.
- Documented Lombok **`@Setter`** (and **`AccessLevel.NONE`**) plus JPA **`@PrePersist`** / **`@PreUpdate`** on **`Article`**.
- Documented **Spring Data JPA** repositories: **`JpaRepository`**, derived query **method names**, and how to add queries.
- Documented **`ArticleController`** annotations and what breaks if each is omitted (auth deferred to a security pass).
- Documented **`ArticleService`**: **`@Service`**, **`@RequiredArgsConstructor`**, **`@Transactional`** (`readOnly` vs write).
- Documented **`UserPrincipal`**: **`implements UserDetails`** (not `extends`), role in **`SecurityContext`** and JWT flow.
- Documented **`com.kbase.security`** package roles and **`SecurityConfig`** (annotations + **`SecurityFilterChain`**).
- Documented **`JwtService`** (sign/parse, multiple tokens, constructor) and **`@Bean`** vs **`@Component` / `@Service`** for injection.
- **Architecture plan (M2):** logout + token/session lifecycle captured in **§M2a** of `~/.cursor/plans/kbase_ai_architecture_31b482e2.plan.md`.
- Captured **`JwtAuthenticationFilter`** and **`JsonAuthEntryPoint`** in depth; **global `/api/**` auth** + **`CurrentUserService`** pattern; **post-M1 principal-engineer quiz** commitment (see end of Monday section).
- Added **Learning map: path to Kubernetes** (repo-grounded): must-know vs explore/break; canonical copy in **`docs/learning-map-k8s.md`**.

### Learning map: path to Kubernetes (repo-grounded)

*Full tables and paths: [`docs/learning-map-k8s.md`](docs/learning-map-k8s.md). Summary below.*

**Stages vs this repo**

| Stage | Maps to | Notes |
|--------|---------|--------|
| 1. CRUD + MySQL | `src/main/resources/application.yml`, `src/main/resources/db/migration/` | **`KBASE_DB_*`**, **`ddl-auto: validate`**, Flyway owns schema. |
| 2. Test profile | `src/test/resources/application-test.yml`, `KbaseApplicationTests` (`@ActiveProfiles("test")`) | H2, Flyway off — safe experiments. |
| 3. Containerize | *Not in repo yet* — e.g. `Dockerfile` + `.dockerignore` | Same env vars as `application.yml`. |
| 4. K8s manifests | *Not in repo yet* — e.g. `k8s/` or `deploy/k8s/` | JDBC URL uses **Service** DNS (e.g. `mysql`), not `localhost` inside a pod. |

**Need to know before K8s feels easy:** (1) `${…}` config in `application.yml` → later ConfigMap/Secret. (2) **`localhost` in a pod ≠ host MySQL**. (3) Flyway + **`validate`**. (4) Request path: **`SecurityConfig` → `JwtAuthenticationFilter` → `CurrentUserService`**. (5) **`KBASE_JWT_SECRET` / expiration** — inject in cluster, don’t leak.

**Safe to explore / break:** test profile only; auth matchers + bad JWTs; short JWT expiry; service-layer owner rules; Flyway on a **throwaway** DB only.

**Careful:** Flyway on a shared dev DB; real JWT secrets in env or git.

**After you add Docker/K8s files:** wrong image/env → CrashLoop; wrong Service selectors → no traffic — use `kubectl logs` / `kubectl describe`.

---

### Questions & answers

#### What does `@ManyToOne(optional = false)` mean? (and how is it different from `fetch` and `@JoinColumn(nullable = …)`?)

In JPA, **`optional`** on a relationship answers: **“May this reference be missing?”**

- **`optional = false`** means the association is **required**: semantically, every `Article` **must** have that related entity. The persistence provider aligns this with a **non-null foreign key** when you also declare **`@JoinColumn(nullable = false)`** (as on `created_by` / `updated_by`). Together they tell Hibernate: do not treat this as an optional pointer; the row is invalid without the parent `User`.
- **`optional = true`** (the **default** for `@ManyToOne`) means the association **may be absent**. The FK column **can be NULL** in the database unless you override with **`nullable = false`** on `@JoinColumn` (then mapping and semantics can disagree — usually you keep **`optional` and `nullable` consistent**).

**Important: `optional` is not about loading strategy.** That is **`fetch`**:

- **`FetchType.LAZY`** (what you use): the related `User` is **not** loaded when you load `Article`; Hibernate loads it when you **first access** `getCreatedBy()` / `getUpdatedBy()`, as long as the persistence context is still open (and you didn’t trigger a lazy-init error, e.g. outside a transaction with `open-in-view` disabled — your `application.yml` sets **`open-in-view: false`**, so service layer should stay **@Transactional** on reads that navigate to lazy associations).

- **`FetchType.EAGER`** would load the `User` together with `Article` more aggressively (you generally prefer **lazy** on `@ManyToOne` from child to parent to avoid accidental N+1 or huge graphs unless you tune fetches).

**At persist time:** If `optional = false` and you call **`persist(article)`** with **`createdBy`** still **null**, you can get an error when flushing, or inconsistent state, depending on provider — you should always set required associations before save. That matches your **`ArticleService`**, which sets **`createdBy`** and **`updatedBy`** from the authenticated user.

**Contrast with `folder` on the same entity:** `folder` uses the default **`optional = true`** and a nullable **`folder_id`**, so an article may exist **without** a folder (“uncategorized”) by design. **`createdBy` / `updatedBy`** are **not** optional — every article row must record who created it and who last updated it for audit and access control.

#### The database column is `NOT NULL`. Is `@JoinColumn(nullable = false)` mandatory?

**For the database: no.** `NOT NULL` on the actual column is enforced by MySQL on every `INSERT` / `UPDATE`. Hibernate does not “turn off” that rule if you omit `nullable = false` or set it wrong.

**For the mapping: you still want it aligned.** Reasons:

1. **`spring.jpa.hibernate.ddl-auto: validate`** (as in your `application.yml`) compares the entity metadata to the schema. If Hibernate thinks the column is nullable but the DB says not null, you can get **validation errors** or, worse, **surprises** only when you rely on generated DDL elsewhere.
2. **If you ever generate DDL from entities**, `nullable` on `@JoinColumn` drives whether the generated column is nullable — drift here becomes real schema bugs.
3. **Readability** — the next person (or you in six months) sees in one place that the FK must exist; it matches Flyway and the ER picture.
4. **Pair with `optional`:** on `@ManyToOne`, **`optional = false`** means “this association is required in the object model”; **`@JoinColumn(nullable = false)`** means “the FK column is non-null in the schema.” They answer slightly different questions but should **agree** — required association + nullable join column is a foot-gun.

**Bottom line:** the DB does not need the annotation to enforce `NOT NULL`; the annotation keeps the **JPA model honest** with that constraint and with **`optional`**, and it matters for **validate** and any **DDL tooling**.

#### Why `Instant` for `created_at` / `updated_at`? Isn’t it “just a timestamp”?

It **is** a timestamp: a single moment in time. **`java.time.Instant`** means that moment on the **UTC timeline** (epoch-based nanoseconds). It does **not** carry a calendar zone or “local wall clock” by itself.

- **`Instant`** fits **audit fields**: “when did this row change?” — comparable across servers and regions without ambiguity.
- **`LocalDateTime`**: date + time **without** zone — fine for concepts like “store hours,” easy to misuse for global audit if the zone was implicit.
- **`OffsetDateTime` / `ZonedDateTime`**: use when the **offset or zone is part of the business data** (e.g. a scheduled meeting in Tokyo).
- **`java.sql.Timestamp` / `java.util.Date`**: legacy; avoid in new domain code.

With **Spring Boot 3** and **Hibernate 6**, mapping **`TIMESTAMP(6)`** (Flyway / MySQL) to **`Instant`** is standard; **`@PrePersist` / `@PreUpdate`** with **`Instant.now()`** is the usual pattern.

#### How does timestamp conversion actually flow? (DB → API → UI)

| Layer | What happens |
|--------|----------------|
| **Database** | Column holds a SQL temporal type (e.g. **`TIMESTAMP(6)`**). The JDBC driver reads/writes it. |
| **Hibernate** | Maps that value ↔ **`Instant`** on load/persist — **no hand-rolled conversion** in the entity for normal CRUD. |
| **Java** | **`Instant`** is always “that instant in UTC” in the API of `java.time`. |
| **JSON (REST)** | **Jackson** (defaults in Spring Boot) serializes **`Instant`** as ISO‑8601 UTC, e.g. **`2026-03-30T18:45:12.123Z`**. Clients parse that string back to **`Instant`** on the way in. |
| **UI / human display** | **`Instant` does not** format for “user’s timezone.” Convert only when displaying: e.g. **`instant.atZone(ZoneId.of("…"))`** and format, or let the browser interpret the **`Z`** string with its date APIs. |

**Summary:** persistence and REST stay on **one UTC instant** (`Instant` / **`…Z`** strings). **Local clock** is a **formatting concern** at the edge (or a dedicated DTO), not something you split across random layers.

#### `Article.articleTags`: what is in the list? `CascadeType.ALL`? `orphanRemoval = true`?

**What the list holds:** **`List<ArticleTag>`** — not raw **`Tag`** names only, but **link entities** (`article_tags` rows): one element per **(article, tag)** edge, with link-level audit and a reference to **`Tag`**. The API still exposes tag **strings** via **`getTagValuesSorted()`** (delegating through each link).

**`CascadeType.ALL`:** Operations on **`Article`** cascade to its **`ArticleTag`** children — persist, merge, remove, etc. In practice: when you **`save`** an article after changing the collection, Hibernate **writes or deletes link rows** to match. When you **delete** an article, cascade **remove** deletes those **`ArticleTag`** / `article_tags` rows (your FK **`ON DELETE CASCADE`** from **`articles`** reinforces the same outcome).

**`orphanRemoval = true`:** An **orphan** is a child **`ArticleTag`** that **was** in **`articleTags`** but is **no longer in the collection** after you mutate it (e.g. **`clear()`** or remove one entry) while the **`Article`** is still managed. Hibernate **deletes those rows on flush** — you do not call **`remove()`** on each link by hand. That is why **`replaceTagLinks`** can **`clear()`** then **`add(...)`**: old links are removed from the list → Hibernate deletes them; new links are inserted.

#### Lombok `@Setter` on **`Article`**: why keep it? Why **`@Setter(AccessLevel.NONE)`** on some fields?

**Class-level `@Setter`** tells Lombok to generate **`setX(...)`** for non-final fields **except** where you override per field.

You **still need** those setters for normal columns the service mutates: **`setTitle`**, **`setContent`**, **`setFolder`**, **`setCreatedBy`**, **`setUpdatedBy`**, etc. **`@Setter` is not redundant** just because **`articleTags`** is updated via **`add` / `clear`** — only the **collection** is special.

**`@Setter(AccessLevel.NONE)`** on a field **suppresses** that field’s setter. Typical reasons on **`Article`**:

- **`id`**, **`createdAt`**, **`updatedAt`** — controlled by persistence (**generated id**, **`@PrePersist` / `@PreUpdate`**) so callers don’t overwrite audit or primary key casually.
- **`articleTags`** — Hibernate wraps the collection in a **tracked** implementation; **replacing** the whole **`List`** with **`setArticleTags(new ArrayList<>())`** would break that tracking. You **mutate** the existing list (**`add` / `clear`**) instead.

#### What are **`@PrePersist`** and **`@PreUpdate`**?

They are **JPA entity lifecycle callbacks** (Hibernate invokes them at defined points):

| Annotation | Runs when |
|------------|-----------|
| **`@PrePersist`** | Immediately **before** the provider **`INSERT`**s a **new** entity (first persist). |
| **`@PreUpdate`** | Immediately **before** an **`UPDATE`** of an **existing** entity (dirty state flushed). |

**On `Article`:** **`prePersist`** sets **`createdAt`** and **`updatedAt`** to **`Instant.now()`** so create paths don’t have to set timestamps in the service. **`preUpdate`** sets **`updatedAt`** to **`Instant.now()`** on each update flush so “last modified” moves forward with the row.

They run as part of Hibernate’s flush lifecycle (exact timing still follows dirty checking and transaction boundaries). **`createdAt` / `updatedAt`** use **`@Setter(AccessLevel.NONE)`** so application code doesn’t fight the callbacks for audit fields.

#### Spring Data JPA repositories: what is `ArticleRepository`? Method names? How do I add methods?

**What it is:** A **`public interface`** extends **`JpaRepository<Article, Long>`**. You **do not** write the implementation: Spring Data JPA generates a **proxy at startup** that runs **`EntityManager`** / Hibernate queries behind your method names. The first type parameter is the **entity**; the second is the **primary key** type (**`Long`** for **`Article.id`**).

**What you get for free from `JpaRepository`:** **`save`**, **`findById`**, **`findAll`**, **`deleteById`**, **`count`**, etc. Your interface **adds** project-specific queries as **declared methods**.

**Derived query methods (method name parsing):** Spring parses the method name and builds a query from properties of **`Article`** and **associations** (via dots in the name, mapped to nested paths).

| Pattern | Meaning (example) |
|--------|---------------------|
| **`find…By`** / **`get…By`** / **`read…By`** / **`query…By`** | Introduces conditions after **`By`**. |
| **`And` / `Or`** | Combine predicates. |
| **`OrderBy…Asc` / `Desc`** | Sort on a property (e.g. **`OrderByUpdatedAtDesc`**). |
| **Property path** | **`Title`**, **`title`** → column **`title`**. **`CreatedBy`** → association **`createdBy`**. **`CreatedBy_Id`** → **`createdBy.id`** (FK **`created_by`**), useful when you only filter by user id without loading **`User`**. |
| **Return type** | **`Optional<Article>`** for zero or one row; **`List<Article>`** for many; **`long`** / **`int`** for **`count…`**. |

**Your **`ArticleRepository`** examples:**

- **`findAllByCreatedBy_IdOrderByUpdatedAtDesc(Long createdById)`** — all articles whose **`created_by`** equals that user id, newest **`updated_at`** first.
- **`findByIdAndCreatedBy_Id(Long id, Long createdById)`** — one article by primary key **and** owner (so users can’t see others’ articles by id).
- **`countByFolder_Id(Long folderId)`** — how many articles in that folder.

**How to add a new method:**

1. **Derived query (preferred when simple):** Add a method to the interface whose **name and parameters** match the naming rules above. If the name is invalid or ambiguous, the app **fails to start** with a clear error — fix the spelling or split into **`@Query`**.
2. **`@Query`** with **JPQL** (or native SQL with **`nativeQuery = true`**): use when the query is **not** expressible cleanly as a name, or you need **joins**, **`LIMIT`**, etc. Example: **`@Query("select a from Article a where …")`**.
3. Sometimes **`Specification`** / **`JpaSpecificationExecutor`** (Criteria API) for dynamic filters.

**Docs:** Spring’s **“Query creation”** and **“Supported keywords”** in the reference for the full list (**`Between`**, **`Like`**, **`In`**, etc.).

#### `ArticleController`: what each annotation does — if it were **missing**?

**Class-level**

- **`@RestController`** — Without it (and without **`@ResponseBody`** on methods): return values are treated as **view names**, not JSON. With **neither** `@Controller` **nor** `@RestController`, this class is **not** a web endpoint bean.
- **`@RequestMapping("/api/articles")`** — Without it: no shared prefix; you must repeat full paths on every method or risk collisions at **`/`**.
- **`@RequiredArgsConstructor`** — Without a replacement constructor or **`@Autowired`**: **`articleService`** may not inject → **startup failure**.

**HTTP mapping**

- **`@GetMapping` / `@PostMapping` / `@PutMapping` / `@DeleteMapping`** on a method — Without it: that **verb** is **not** registered → **404** for that operation.
- **Path on mapping** (e.g. **`"/{id}"`**) — Wrong or missing: URL segments don’t match the API you want; **`{id}`** must align with **`@PathVariable`**.

**Parameters**

- **`@PathVariable("id")`** — Without it: **`id`** from the URL isn’t bound; **wrong or mismatched name** → binding errors.
- **`@RequestBody`** — Without it: JSON body isn’t bound to **`ArticleRequest`**.
- **`@Valid`** — Without it: **`@NotBlank` / `@Size`** on the request aren’t enforced automatically before the service → invalid input can slip through unless validated elsewhere.

**Response status**

- **`@ResponseStatus(CREATED)`** on create — Without it: default success often **200** instead of **201** (clients expecting **201** may misbehave).
- **`@ResponseStatus(NO_CONTENT)`** on delete — Without it: **`void`** may still end up **200** with empty body in many setups; **204** is clearer for “success, no body.”

**Authentication (detail later)**

- **`@AuthenticationPrincipal UserPrincipal principal`** — Injects the **current user** from Spring Security. **How it works** (JWT filter, context) is a **security** topic; without it you’d need another way to obtain the user id in the controller.

#### `ArticleService`: what do **`@Service`**, **`@RequiredArgsConstructor`**, **`@Transactional`** do?

**Class-level**

- **`@Service`** — Spring **stereotype**: registers the class as a **bean** (service-layer role). Enables **constructor injection** of **`ArticleRepository`**, **`CurrentUserService`**, etc. Same idea as **`@Component`**, clearer intent.
- **`@RequiredArgsConstructor`** (Lombok) — Generates a constructor for **`final`** fields so Spring can **inject** dependencies without a hand-written constructor.

**Method-level — `org.springframework.transaction.annotation.Transactional`**

- **`@Transactional(readOnly = true)`** (e.g. **`index`**, **`get`**) — Runs the method in a **single DB transaction** marked **read-only** (optimization / hint: no writes). With **`open-in-view: false`**, you still need a transaction for methods that **load entities** and traverse **lazy** associations before returning — otherwise you risk **`LazyInitializationException`** after the method exits.
- **`@Transactional`** (no args) on **`create`**, **`update`**, **`delete`** — **Read/write** transaction: **`save` / `delete`** and flushes participate in **one** boundary; default rollback on unchecked exceptions keeps multi-step updates **atomic**.

**Private helpers** (`resolveTags`, `resolveFolder`, `toResponse`) — **no** annotations; they run inside the **caller’s** transaction.

**Not annotations on this class:** **`ResponseStatusException`** and **`HttpStatus`** are normal types used in **`orElseThrow`**; **`@link` in Javadoc** is a Javadoc tag, not Java.

#### What is **`UserPrincipal`**? Does it **extend** anything?

It **`implements`** **`org.springframework.security.core.userdetails.UserDetails`** — it does **not** use **`extends`** (no superclass). In Java terms it **is-a** **`UserDetails`** via the interface.

**What `UserDetails` is:** Spring Security’s contract for **“who is authenticated”**. An **`Authentication`** in the **`SecurityContext`** often carries a **`UserDetails`** (or compatible) object as **`getPrincipal()`**, so the framework can read **username**, **password/credentials**, **authorities**, and **account flags** (expired, locked, disabled, …).

**What `UserPrincipal` adds:** A thin adapter from your JPA **`User`** entity — copies **`id`**, **`email`**, **`passwordHash`** so the JWT filter can place a **`UserPrincipal`** in the context **without** putting the full **`User`** entity there. **`getUsername()`** returns **`email`**; **`getAuthorities()`** returns **`ROLE_USER`** (baseline); **`getPassword()`** returns the stored hash (JWT paths don’t rely on form password comparison in the filter, but the interface contract is satisfied).

**Summary:** **`UserPrincipal`** is your app’s concrete **`UserDetails`**, built after **`JwtAuthenticationFilter`** validates the token and loads the user row.

#### `com.kbase.security`: brief overview of each file

| File | Role |
|------|------|
| **`SecurityConfig`** | Wires Spring Security: **CORS**, **stateless** sessions, **path rules** (`permitAll` vs **`authenticated`**), plugs in **`JwtAuthenticationFilter`** and JSON **401** entry point; exposes **`PasswordEncoder`**, **`AuthenticationManager`**. |
| **`JwtAuthenticationFilter`** | **Once-per-request**: reads **`Authorization: Bearer`**, parses JWT via **`JwtService`**, loads **`User`**, sets **`UserPrincipal`** on **`SecurityContextHolder`**. |
| **`JwtService`** | **Sign** tokens at login/register; **parse** subject (user id) on each request. |
| **`UserPrincipal`** | **`UserDetails`** implementation stored as **`Authentication`** principal. |
| **`JsonAuthEntryPoint`** | Unauthenticated access to protected resources → **401** JSON body (not HTML redirect). |
| **`CurrentUserService`** | **`requireUserId()`** from **`SecurityContext`** for services (controllers stay free of **`@AuthenticationPrincipal`**). |

#### `SecurityConfig`: annotations and what the class configures

**Class-level annotations**

- **`@Configuration`** — Spring treats this class as a **source of `@Bean` definitions** (not a web controller).
- **`@EnableWebSecurity`** — Enables Spring Security’s **web** stack (filter chain, method security hooks, etc.) for this application.
- **`@RequiredArgsConstructor`** (Lombok) — Generates a constructor for the **`final`** **`JwtAuthenticationFilter`** and **`JsonAuthEntryPoint`** fields so Spring **injects** them into this config bean.

**`@Bean SecurityFilterChain filterChain(HttpSecurity http)`** — The **main** security setup (Spring Boot 3 / Security 6 **lambda DSL**):

| Part of `http` chain | Purpose |
|----------------------|--------|
| **`csrf.disable()`** | REST APIs using **JWT in headers** typically **disable** CSRF (no browser cookie session for CSRF to protect in the classic way). |
| **`cors(...)`** | Uses the **`corsConfigurationSource()`** bean so browsers can call the API cross-origin (dev / SPAs). |
| **`sessionCreationPolicy(STATELESS)`** | **No** HTTP session; each request is **independent**; auth comes from **JWT** (server doesn’t store session state for login). |
| **`authenticationEntryPoint(jsonAuthEntryPoint)`** | When a user hits a **protected** URL **without** valid auth, this runs → **JSON 401** instead of redirecting to a login page. |
| **`authorizeHttpRequests`** | **First matching rule wins:** **`permitAll`** for **`/api/auth/register`**, **`login`**, **`/error`**; **`authenticated()`** for **`/api/**`**; **`anyRequest().permitAll()`** for everything else (tighten later if you want default-deny outside `/api`). |
| **`addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)`** | Runs your **JWT filter** early so **`SecurityContext`** can be filled **before** authorization checks. |

**`@Bean CorsConfigurationSource`** — Registers global CORS (allowed origins/methods/headers) for **`/**`**.

**`@Bean PasswordEncoder`** — **`BCryptPasswordEncoder`**; **`AuthService`** hashes passwords and **`UserPrincipal`** exposes the hash for **`UserDetails`** contract.

**`@Bean AuthenticationManager`** — Exposes Spring’s **`AuthenticationManager`** bean (useful if you add password-based **`AuthenticationManager`**.authenticate later); login today uses **`UserRepository`** + **`JwtService`** directly.

#### What does **`JwtService`** do? Multiple tokens per user? Why an explicit **constructor**?

**Roles**

- **`generateToken(User user)`** — Builds a **signed JWT** (**HS256**) with **`sub`** = **`user.getId()`**, **`iat`** = now, **`exp`** = now + **`kbase.jwt.expiration-ms`**, signed with **`kbase.jwt.secret`** (via **`SecretKey`**).
- **`parseUserId(String token)`** — Verifies signature + expiry, returns **`Long`** user id from **`sub`**; **`JwtException`** if bad/expired.

**Flow:** **`AuthService`** issues tokens on register/login; **`JwtAuthenticationFilter`** parses **`Authorization: Bearer …`** on each request.

**Multiple tokens for the same user?** **Yes.** Each **`generateToken`** call mints a **new** JWT. M1 has **no** server-side “one active session per user” or revocation list — several logins ⇒ several valid tokens until each **`exp`**. Tighter **logout / refresh / denylist** is **M2** (see plan).

**Why a constructor (not only Lombok)?** **`final`** fields **`signingKey`** and **`expirationMs`**; constructor **injects** **`@Value`** props, **validates** secret length (≥ **32** bytes for HS256), **derives** **`SecretKey`** once at startup — fail fast instead of per-request.

#### **`@Bean` vs `@Component` / `@Service`** (injection)

- **`@Service`**, **`@Component`**, **`@Repository`**, **`@Controller`**: mark a **class**; **component scan** creates **one bean** for that type — **interchangeable for DI** chooser picks by **layer / meaning** (`@Repository` also enables **exception translation**).
- **`@Bean`** on a **`@Configuration` method**: Spring calls the method and registers the **return value** — for **library types**, **`SecurityFilterChain`**, factories, or **multiple** instances.

Injection is the same **once** the object is a bean; **how** it is registered differs.

#### What is **`JwtAuthenticationFilter`** for? (purpose + flow)

**Purpose:** Run **early** in the Servlet chain and turn a valid **`Authorization: Bearer …`** (JWT) header into Spring Security **`Authentication`** on **`SecurityContextHolder`**, so later code (authorization checks, **`CurrentUserService`**) sees **who** is logged in.

**Mechanics**

- Extends **`OncePerRequestFilter`** — guaranteed **once per request** (not repeated on forwards), unlike a plain **`Filter`** in some containers.
- **No** `Bearer` header → **do nothing** to the context; call **`filterChain.doFilter`** (request may still be anonymous; **`SecurityConfig`** decides **401** on **`/api/**`**).
- **Has** header → strip **`Bearer `**, **`jwtService.parseUserId(token)`** (signature + expiry). Load **`User`** by id; if present and **`SecurityContextHolder.getContext().getAuthentication()`** is still **null**, build **`UserPrincipal`**, wrap in **`UsernamePasswordAuthenticationToken`**, set **`WebAuthenticationDetails`**, **`setAuthentication(auth)`**.
- **Why `authentication == null`?** Avoid **replacing** an already-established **`Authentication`** on the same request.
- **Invalid/expired token:** catch block **swallows**; context stays empty; protected route → **`JsonAuthEntryPoint`** (**401**).

**Not** this filter’s job: issuing tokens (that’s **`AuthService` + `JwtService.generateToken`**); **business** authorization (owner checks — mostly service layer; **RBAC** later).

#### What does **`JsonAuthEntryPoint`** do?

Implements **`AuthenticationEntryPoint#commence`**: Spring Security invokes it when a request hits a **rule that requires authentication** but **`SecurityContext`** has **no** authenticated principal (missing/invalid JWT, no header on **`/api/articles`**, etc.).

**Response:** **HTTP 401**, **`Content-Type: application/json`**, body like **`{"code":"unauthorized","message":"Authentication required"}`** (via **`ObjectMapper`**).

**Contrast:** **401** = “**who are you?**” **403** = “**I know you, you’re not allowed**” — **403** comes from **`AccessDeniedHandler`** (not customized in M1). **401** is what unauthenticated users get on **`/api/**`**.

#### **M1 auth layout:** global **`/api/**`** rule + **`CurrentUserService`**

- **`SecurityConfig`:** **`permitAll`** only **`/api/auth/register`**, **`/api/auth/login`**, **`/error`**; **`/api/**`** → **`authenticated()`**. **`STATELESS`** session; **no** server session cookie for API auth.
- **`JwtAuthenticationFilter`** + **`JwtService`** = establish identity **per request**.
- **`CurrentUserService.requireUserId()`** = read **`UserPrincipal`** from context for **mutations / owner-scoped** work; **controllers** stay free of **`@AuthenticationPrincipal`**. **Article/folder `index` / `list` / `get`** are intentionally **Global read** until RBAC; **create/update/delete** still tie to **`created_by`** where coded.

#### **Post-M1 — principal engineer quiz (commitment)**

When **Milestone 1 is signed off**, use this **`learnings.md`** (especially **Spring Security**, **JPA**, **transactions**, **Flyway vs `validate`**) as the syllabus. **Quiz style:** probing **why** and **tradeoffs** (e.g. stateless JWT vs session, filter order, **401 vs 403**, multiple valid tokens, **`open-in-view: false`** + **`@Transactional`**, composite keys vs surrogate **`id`** on link tables), not only definitions.

**Session instruction (for AI assistant):** adopt a **principal engineer** stance; ask short oral-exam questions from the journal, follow up on weak answers, reference **`SecurityConfig` → filter → context → service** as the request path.

---

## 2025-03-27 (Friday)

### Work done

- **Architecture (KBase AI):** Phased plan for Spring Boot + MySQL baseline, JWT in M1, feature flags for future ML search, import baseline before Kafka, Python/Docker deferred; later iterations switched datastore to **MySQL**, tightened milestone order (CRUD + auth together), removed nullable `owner_id` in favor of **`users` + JWT**, then evolved articles/folders to **audit columns** (`created_by`, `updated_by`, `updated_at`; **`users.updated_at`**).
- **Schema / domain:** Flyway **`V1__baseline`** for users, folders (flat — no `parent_id`), articles, **`tags`** + **`article_tags`** link with per-row audit; **`article_tags`** has surrogate **`id`** + **`UNIQUE (article_id, tag_id)`**; **ArticleTag** maps **`@Id`** **`GenerationType.IDENTITY`** (replaced pure `@ElementCollection` for tags).
- **Backend stack:** Spring Boot **3.4**, JPA, Security + JWT (**jjwt**), Flyway, Lombok (**`@Getter` / `@Setter` / `@NoArgsConstructor` / `@RequiredArgsConstructor`**), validation on DTOs.
- **Package rename:** **`com.kbase.domain` → `com.kbase.model`** for entities.
- **Folder / article rules:** Tried **required `folder_id`** on articles, then **reverted** — articles may omit folder again (`NULL` `folder_id`, `ON DELETE SET NULL`).
- **Repo hygiene:** Removed empty legacy **`src/test/java/1`** and unused **`src/main/resources/templates/`**.

### Questions & answers (that day — brief index)

| Question | Short answer |
|----------|----------------|
| What are **correlationId** and **idempotency key** in events? | **Correlation ID** ties one logical flow across services/logs. **Idempotency key** means “same logical operation once” safe under retries/duplicates. You chose to defer both in v1. |
| **Kafka** — why, and for import? | Durable log: decouple, scale consumers, fan-out, DLQ. **Not** in baseline import; use after Spring **`import_job`** + batches is solid. |
| **MySQL** instead of Postgres? | Plan + app target MySQL 8 / utf8mb4; keyword search later as FULLTEXT/LIKE; vector TBD at ML time. |
| **Milestone order** / vectors | Start **CRUD baseline**; no vector strategy until ML; you then folded **JWT + `users`** into M1. |
| **Properties removed** from old `pom.xml`? | Encoding, **`start-class`**, Lombok/log4jdbc/REST Assured versions (deps dropped); **Java 8 → 17**; added **`jjwt.version`**. |
| What are **Lombok**, **log4jdbc**, **REST Assured**? | Lombok: compile-time codegen from annotations. log4jdbc: JDBC SQL logging wrapper. REST Assured: fluent HTTP API testing DSL. |
| **`spring-boot-starter-web`** vs **`spring-boot-starter-test`**? | Web = runtime API server; test scope starter = JUnit/Mockito/Spring Test **only for tests**, not in prod JAR. |
| What is a **BOM** (Maven)? | **Bill of Materials** — central **`dependencyManagement`** versions (e.g. Spring Boot parent); starters consume those versions. |
| **jjwt-api** vs **jjwt-impl** vs **jjwt-jackson**? | API at compile time; impl + Jackson at **runtime** for sign/verify and JSON claims. |
| **`target/`** folder? | Maven build output (`classes`, `test-classes`, JARs); gitignored; safe to delete and rebuild. |
| **`application.yml`** — what it controls / when to change? | DataSource, JPA (`validate`, open-in-view), Flyway, custom **`kbase.jwt.*`**, port, logging; change per env/security/tuning — not business rules. |
| **`templates/`** folder? | Leftover from old project; empty; for Thymeleaf/server HTML — removed; REST-only app doesn’t need it. |
| **`KbaseApplication` + `@SpringBootApplication`?** | Entry point + **auto-config + component scan** under `com.kbase`; without it, Boot doesn’t wire the stack. |
| **`domain` → `model` package?** | Yes — naming preference; still under scanned `com.kbase`. |
| Star imports **`jakarta.persistence.*`** / **`java.util.*`**? | Legal; many style guides prefer **explicit** imports for clarity and static analysis. |
| **`@Entity`, `@Table`, `@Getter`, `@Setter`, `@NoArgsConstructor`** on `Article`? | Mapping + Lombok boilerplate + JPA no-arg ctor requirement. |
| **`@Id`, `@GeneratedValue(IDENTITY)`, `@Setter(NONE)` on `id`?** | PK, DB-assigned id, block mutating id from app code. |
| Why was **`folder`** nullable on `Article`? | Allow **uncategorized** articles (`folder_id` NULL); you asked to require folder, then **reverted** to optional again. |
| **`@JoinColumn(name = "folder_id")`** without `nullable`? | Default **nullable** on join column matches optional `ManyToOne` / nullable FK in DB. |

---

## Template for a new day

```markdown
## YYYY-MM-DD (Weekday)

### Work done
- ...

### Questions & answers

#### Short table (optional)
| Question | Short answer |
|----------|--------------|
| ... | ... |

#### Topic title (detailed — when useful)
Paragraphs, edge cases, how this shows up in *your* codebase, trade-offs, pointers to classes/config.
```

---

*After answers in chat: say **“add to learnings”** (and which date if not “today”), and whether you want **brief** or **detailed**.*
