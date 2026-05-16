# M1 Follow-up Quiz — 20 Questions

Answer each question in writing. Aim for the "why" and tradeoffs, not just definitions.

---

**1.** `@Transactional(readOnly = true)` is on `ArticleService.index()`. What does `readOnly = true` actually tell Hibernate and the DB driver, and does it *prevent* you from accidentally calling `save()` inside that method?

**2.** `CurrentUserService.requireUserId()` reads from `SecurityContextHolder`. What is the scope of the `SecurityContext` — is it per-request, per-thread, per-JVM? What happens if you access it from a `@Async` background thread?

**3.** `JwtService` validates secret length (≥ 32 bytes) in the constructor and fails fast at startup. Why is this better than failing at the first login request?

**4.** `ArticleRepository` has `findByIdAndCreatedBy_Id(Long id, Long createdById)`. Why does this method exist separately from `findById(Long id)`? What security property does it enforce at the query level?

**5.** `@PrePersist` sets both `createdAt` and `updatedAt`. `@PreUpdate` sets only `updatedAt`. What would go wrong if you accidentally put `createdAt = Instant.now()` inside `@PreUpdate` as well?

**6.** The `local` dev profile seeds data with `LocalDevDataSeeder`. It uses `@ConditionalOnProperty` as well as `@Profile("local")`. Why are both conditions needed — what does each one guard against independently?

**7.** Pagination uses `@PageableDefault(size = 20)` on the controller and `spring.data.web.pageable.max-page-size: 100` in config. What is the difference between these two settings — which one protects the server and which one improves the client experience?

**8.** `SecurityConfig` has `anyRequest().permitAll()` as the last rule after `authenticated()` for `/api/**`. Is this safe? What would change if you flipped it to `anyRequest().authenticated()`?

**9.** `Article.articleTags` has `CascadeType.ALL` and `orphanRemoval = true`. Explain what each does independently. What would break if you removed `orphanRemoval = true` but kept `CascadeType.ALL` and then called `article.getArticleTags().clear()`?

**10.** `JwtAuthenticationFilter` extends `OncePerRequestFilter` instead of implementing `javax.servlet.Filter` directly. What problem does `OncePerRequestFilter` solve that a plain `Filter` does not guarantee?

**11.** `ddl-auto: validate` fails the app on startup if the schema doesn't match. Give a concrete example of a code change that would cause this validation to fail, and how you'd fix it correctly (not by changing `ddl-auto`).

**12.** The `test` profile uses H2 with `ddl-auto: create-drop` and Flyway disabled. If you add a new `@Column(nullable = false)` field to `Article` without a default, what happens when `ArticleServiceTest` runs? Does it pass or fail, and why?

**13.** `BCryptPasswordEncoder` is used for password hashing. BCrypt is intentionally slow. Why is that slowness a feature and not a bug for password storage?

**14.** `RestExceptionHandler` uses `@RestControllerAdvice`. If you threw a `ResponseStatusException(404)` from inside a `@Component` that is not a controller or service called from a controller — say, from a Kafka listener — would `RestExceptionHandler` catch it? Why or why not?

**15.** `Article` has `folder` as an optional `@ManyToOne` (nullable FK). The Flyway migration uses `ON DELETE SET NULL` for `folder_id`. What does that mean in practice — what happens in the DB and in the JPA entity when a `Folder` is deleted?

**16.** `JwtService.generateToken()` is called on every login. Two logins from the same user produce two different tokens. What is the only thing that makes these tokens different from each other structurally (given the current implementation)?

**17.** `spring.mvc.throw-exception-if-no-handler-found: true` is set in `application.yml`. What happens without this setting when a client hits an unmapped route like `GET /api/typo`, and what does enabling it change?

**18.** `@PageableDefault` sets `sort = "updatedAt,desc"` for articles. If a client sends `?sort=id,asc` explicitly, which sort wins? What config would you use to prevent clients from sorting by arbitrary columns?

**19.** The `Dockerfile` uses a multi-stage build. If you removed the second `FROM` and just used the Maven build stage as the final image, what would be the practical consequences of shipping that image?

**20.** In `SecurityConfig`, CSRF is disabled. Explain why CSRF is not a concern for this API in its current form, and describe a scenario where you *would* need to re-enable it or use an alternative mitigation.

---

*When done: review weak answers against `learnings.md` and the architecture plan before the M1 sign-off.*
