# Implementation plan

Each **step** = 1 branch + a few small commits (see the commit rule in `AGENTS.md`).
When a step is done, tick it `[x]` and add the date. This file is the only place where progress is tracked.

Legend: 🧠 = new Kafka concept learned in that step. 🗄️ = new Hibernate / JPA concept learned in that step.

Database access uses **Spring Data JPA with Hibernate** (Spring Boot's default JPA provider); the schema is owned by **Flyway**
(`spring.jpa.hibernate.ddl-auto=validate`, Hibernate never alters tables). SQL logging stays on in dev so every generated query is visible.

## Phase 0: Foundations

- [x] **0.1** Project rules and docs: `AGENTS.md`, `CLAUDE.md`, `.editorconfig`, `.gitattributes`, `.gitignore`, `docs/` (2026-12-08)
- [x] **0.2** Maven parent + Maven Wrapper + Spotless (enforces tabs) + empty skeletons of the two `platform/` modules (2026-12-08)
      Spring Boot 4.2.0, Maven 3.10.2 via script-only wrapper (checksum pinned), Spotless 3.12.0, enforcer requires JDK 25+.
      On Windows run `.\mvnw.cmd` (or `./mvnw` in Git Bash).
- [x] **0.3** `infra/docker-compose.yml`: Kafka (KRaft), Kafka UI, PostgreSQL (5 databases pre-created), Mailpit. Verify it runs. (2026-12-08)
      🧠 Broker, KRaft, listeners; create a topic by hand and send/receive a message in Kafka UI
      Verified: all containers healthy, Kafka produce/consume round-trip, auto-create rejected, 5 databases present.
      PostgreSQL is on host port **5433** (5432 is a local install). Hands-on guide: `docs/infra.md`.

## Phase 1: Shared platform

- [x] **1.1** `eduflow-common` errors and messages: `MessageKey`, `BusinessException`, `ApiErrorResponse`, global exception handler, `messages-common.properties`, `MessageKeysConsistencyTest` (2026-12-08)
      Keys are enums implementing `MessageKey`; `MessageCatalogChecker` is itself tested against a deliberately broken file.
      Shared beans come from `EduflowCommonAutoConfiguration`. 27 tests, `mvnw verify` green.
- [x] **1.2** `eduflow-contracts`: `EventEnvelope` (eventId, type, version, occurredAt, payload), event records, `EventTopics` (2026-12-09)
      🧠 Event envelope, schema version, message key
      10 payload records behind a sealed `EventPayload`; `EventType` maps type name → version, class, topic.
      Plain Java (no Spring, no Jackson). Event catalogue: `docs/architecture.md` §4. 14 tests, `mvnw verify` green.
- **1.3** `eduflow-common` Kafka, split into three steps (one branch each) to keep commits small:
  - [x] **1.3a** JSON serializer / deserializer for `EventEnvelope` (payload class resolved from the `type` field) (2026-12-09)
        🧠 Serialization, why the value carries its own type
        Jackson 3 (`tools.jackson`), ISO dates, unknown fields ignored. Services set
        `spring.kafka.producer.value-serializer` / `consumer.value-deserializer` to the `com.eduflow.common.kafka` classes.
        6 serde tests, `mvnw verify` green.
  - [x] **1.3b** Bounded retry + Dead Letter Topic (`<topic>.DLT`), poison messages straight to the DLT; Kafka Testcontainers test (2026-12-09)
        🧠 Retry, Dead Letter Topic, poison message
        `EduflowKafkaAutoConfiguration`: `DefaultErrorHandler` (`eduflow.kafka.retry.*`, default 3 attempts / 1s) and
        `NewTopics` for every topic + DLT. Consumers use `ErrorHandlingEventEnvelopeDeserializer`.
        43 tests in common (3 against `apache/kafka:4.4.0` in Docker), `mvnw verify` green.
  - [x] **1.3c** `processed_event` table (Flyway `V0_1` shipped in common) + guard for idempotent consumers; PostgreSQL Testcontainers test (2026-12-09)
        🧠 Idempotent consumer
        🗄️ A unique constraint as the idempotency guard: native `INSERT ... ON CONFLICT DO NOTHING` in the same transaction
        as the business change (a failed Hibernate insert would abort the whole PostgreSQL transaction)
        `ProcessedEventGuard.markProcessed(eventId, consumer)` inside the listener's `@Transactional`; registered when
        the service has a `JdbcTemplate`. 50 tests in common (5 against `postgres:18.7-alpine`), `mvnw verify` green.
- [x] **1.4** `eduflow-common` security: JWT filter, `@CurrentUser` (2026-12-09)
      Spring Security resource server, HS256 `JwtDecoder` with issuer check; claims contract in `JwtClaims`
      (`sub` = user id, `email`, `name`, `roles`). Services set `eduflow.security.jwt.secret` (32+ chars) and
      `eduflow.security.public-paths`; role checks with `@PreAuthorize`. 401/403 use `ApiErrorResponse`. 60 tests green.

## Phase 2: user-service

- [x] **2.1** Service skeleton: Spring Boot, PostgreSQL, Flyway, seed data (1 admin, 3 students) (2026-12-10)
      🗄️ First entity (`@Entity`, `@Id`, generated ids), Flyway + `ddl-auto=validate`, `open-in-view=false`, SQL logging
      Port 8081, database `user_db`. Entity `UserAccount` (table `app_user`, UUID v7 ids). Dev-only seed lives in
      `db/seed` (drop that Flyway location outside dev): `admin@eduflow.local`, `student1..3@eduflow.local`,
      all with password `Passw0rd!`. Message keys and their consistency test start in 2.2 (no keys yet).
- [x] **2.2** Sign-up / login API (issues JWT) (2026-12-10)
      🗄️ Spring Data repositories and derived queries (`findByEmail`), handling a unique-constraint violation
      `POST /api/auth/register` → 201 (no token; the frontend goes to login). Taken email → 409
      `register.error.emailTaken`, caught by `existsByEmail` and by the `uk_app_user_email` constraint (race).
      `POST /api/auth/login` → `{accessToken, tokenType, expiresIn, user{id, email, fullName, role}}`; failure → 400
      `login.error.badCredentials` (not 401, which means "token missing/expired" to the frontend). Token TTL
      `eduflow.user.token.ttl` (1h). 16 tests in user-service.
- [x] **2.3** Publish `UserRegistered` (2026-12-10)
      🧠 First producer; inspect the message in Kafka UI
      Sent from a `@TransactionalEventListener(AFTER_COMMIT)` (`UserEventPublisher`), key = userId, async send with
      a logging callback. Dual write: a rolled-back sign-up publishes nothing, but with Kafka down the user is saved
      and the event is lost (logged as `LOST event ...`). Revisit user-service when the outbox exists (5.1).
      Integration tests now share one PostgreSQL + Kafka context (`@IntegrationTest`). 19 tests in user-service.

## Phase 3: course-service

- [x] **3.1** Service skeleton + `topic` and `course` tables + Flyway + seed data (2026-12-10)
      🗄️ `@ManyToOne` (course → topic), `@Enumerated(STRING)`, auditing (`@CreatedDate`, `@LastModifiedDate`)
      Port 8082, database `course_db`. `CourseStatus` = DRAFT / PUBLISHED / UNPUBLISHED; prices in VND (whole numbers).
      Seats left = `total_seats - reserved_seats`. Seed: 4 topics, 8 courses (ids `...0101-0104`, `...0201-0208`);
      "Apache Kafka for Developers" has 3 seats and "UI Design Basics" 1, for the saga demos. No `@Version` yet (5.2).
      Test containers setup is duplicated from user-service: move it to the common test-jar in a common step.
- [x] **3.2** Admin course API (create, edit, publish, unpublish) (2026-12-11)
      🗄️ Persistence context, **dirty checking** (update without calling save), `@Transactional`, when Hibernate flushes
      `/api/admin/courses/{id}` get / `PUT`, `POST` create, `POST .../publish` and `.../unpublish` (ADMIN only);
      `GET /api/topics` (any logged-in user). Rules in `Course`: end ≥ start (400), total seats ≥ reserved (422),
      publish from DRAFT/UNPUBLISHED, unpublish from PUBLISHED (409). Editing is allowed in every status.
      **The admin course list moved to 3.3** (pagination + N+1 belong there). 22 tests in course-service.
- [x] **3.3** Student catalog API (search, filter, pagination) (2026-12-11)
      🗄️ `Pageable`, dynamic filters (Specifications), DTO projections; see an **N+1 query** in the SQL log and fix it with `JOIN FETCH`
      `GET /api/courses` (published only, `q` on title/instructor, `topicId`, soonest start first, 12 per page, max 50)
      and `GET /api/courses/{id}` (404 unless published); login required. `GET /api/admin/courses` adds a `status`
      filter, newest first. Sort is fixed server-side (id as tie-breaker); pages use the `via-dto` JSON shape.
      Topic fetched by an `@EntityGraph` (list) and a JPQL `join fetch` (detail). `CourseQueriesTest` counts
      statements: N+1, fetch join, DTO projection. 34 tests in course-service.
- [x] **3.4** Publish `CoursePublished` / `CourseUpdated` (2026-12-14)
      Only changes students can see: publish → `CoursePublished`, unpublish → `CourseUpdated(published=false)`, edit of
      a published course → `CourseUpdated(published=true)`. Drafts and unpublished courses send nothing (the next
      `CoursePublished` carries the full state). `CourseAdminService` raises the Spring event; `CourseEventPublisher`
      (a copy of `UserEventPublisher`, same dual-write gap) sends it after commit, key = courseId, so all events of a
      course land on one partition, in order. Replace both publishers with the outbox in 5.1. 36 tests in course-service.

## Phase 4: Frontend foundations

- [x] **4.1** Vite + React + TS + Tailwind + shadcn, light palette, `i18n/messages.ts` (2026-12-14)
      Vite 8, React 19, TypeScript 7, oxlint; shadcn `radix-nova` (Radix, Lucide, Geist). Prettier (tabs) runs in
      `npm run lint`; Vitest in `npm test`. Palette as oklch tokens in `src/index.css`; the yellow became `--highlight`
      (shadcn uses `--accent` for hovers), `ui-theme.md` updated. `messages.ts` + a test mirroring the backend rules.
      shadcn components in `src/components/ui` stay as generated (Prettier ignores them). The dev proxy comes with 4.2.
- [x] **4.2** Layout (header, sidebar), router, JWT storage, role-guarded routes (2026-12-14)
      React Router 8 with layout routes as guards; every screen exists as a placeholder naming its step. Session (login
      answer + expiry) in localStorage; ended on expiry, on a 401, or by a logout in another tab. `api.ts` sends the
      token and shows the backend's message, or `common.error.network` when the service is unreachable. Dev proxy by
      path prefix: `/api/auth` → 8081; `/api/courses`, `/api/admin/courses`, `/api/topics` → 8082 (add new prefixes
      with each service). Checked in headless Edge: redirects per role, layout. 20 frontend tests.
- [x] **4.3** SCR01 Login, SCR02 Sign-up (2026-12-14)
      Plain React state forms (no form library) with shadcn card/input/label; sonner toasts for action results. Client
      checks mirror `RegisterRequest`; backend field errors show under each input, other errors as toasts. After login
      the guard returns to the page that asked for it; after sign-up the login opens with the email filled in. Dev builds
      show the seed accounts. Checked end to end in headless Edge (9 scenarios). 26 frontend tests.
- [x] **4.4** SCR03 Catalog, SCR04 Course detail (2026-12-14)
      Card grid with search (debounced), topic chips and pages; filters in the URL so reload / back / links keep them.
      Detail with schedule, seats bar and a disabled Enroll button (enabled in 5.1; the status replaces it in 5.6).
      `useApiGet` (no data library): ignores late answers, keeps data while loading. "Almost full" from 3 seats left.
      Checked in headless Edge, including a draft (404 message) and course-service down (retry). 35 frontend tests.
- [x] **4.5** SCR08 Course management (2026-12-14)
      Table of every course (status badge, reserved / total seats) with search, topic and status filters in the URL.
      Create / edit dialog with client checks mirroring `CourseRequest`; backend field errors under the inputs, other
      errors (e.g. 422 seats below reserved) as toasts. Unpublish asks for confirmation. Checked in headless Edge,
      and on `eduflow.course.events`: publish, edit while published and unpublish each sent one event; a new draft
      and the failed save sent none. 45 frontend tests.

## Phase 5: Enrollment saga (the Kafka core)

- [x] **5.1** enrollment-service: create a `PENDING` enrollment + **Outbox** → `EnrollmentRequested`
      Split in three (Rule 3 and Rule 4: the common change is merged first):
  - [x] **5.1a** Transactional Outbox in `eduflow-common`: `outbox_event` table, `OutboxWriter`, polling `OutboxRelay`
        (2026-12-14)
        🧠 Transactional Outbox, at-least-once publishing, ordering per key
        🗄️ Two writes (business row + outbox row) in one transaction; `TransactionTemplate` vs `@Transactional`
        Shared migration `V0_2` (JSONB envelope, `published_at`; published rows deleted after 7 days). The relay polls
        every 500 ms, sends rows one by one in id order, stops at the first failure, and holds a PostgreSQL advisory
        lock so only one instance relays. user-service and course-service set `spring.flyway.out-of-order` (their dev
        databases already ran V1). Checked on the dev course_db: V0_2 applied out of order, a row inserted by hand was
        on `eduflow.course.events` ~300 ms later. 71 tests in common.
  - [x] **5.1b** enrollment-service skeleton + `POST /api/enrollments` (`PENDING`, one active enrollment per student
        and course) → `EnrollmentRequested` through the outbox; the course is checked by the saga, not by REST
        (2026-12-14)
        Port 8083, enrollment_db. 202 Accepted (the saga answers later); the student comes from the token. A partial
        unique index (`status IN ('PENDING', 'CONFIRMED')`) backs the 409: `saveAndFlush` makes a racing duplicate
        fail inside the method, where it becomes the same 409. The Enroll button of SCR04 now sends the request.
        Checked live: PENDING row, `EnrollmentRequested` on `eduflow.enrollment.events` ~0.8 s later, second click 409.
        11 tests in enrollment-service.
  - [x] **5.1c** user-service and course-service publish through the outbox; remove both after-commit publishers
        (2026-12-14)
        `RegistrationService` and `CourseAdminService` call `OutboxWriter.add` where they published Spring events;
        `UserEventPublisher` and `CourseEventPublisher` are gone. The rollback tests also check that no outbox row is
        left. Checked live with Kafka stopped: publishing a course answered in 219 ms, the row failed 4 times, and
        went out ~8 s after the broker came back. No "LOST event" path remains.
- [x] **5.2** course-service: consume `EnrollmentRequested` → reserve a seat → `SeatReserved` / `SeatRejected`
      (2026-12-14)
      🧠 Consumer, consumer group, optimistic locking when decrementing seats
      🗄️ **Optimistic locking** with `@Version`: two students racing for the last seat, `OptimisticLockException` and retry
      Group `course-service`, 3 listener threads (one per partition), `auto-offset-reset: earliest`. One transaction per
      event: `processed_event` mark, seat count, `seat_reservation` row, answer in the outbox. Rejections:
      `saga.error.courseUnavailable` (unknown, draft or unpublished) and `saga.error.seatUnavailable`. A lost version
      race is retried in the listener (3 attempts, new transaction each) before the shared Kafka retry / DLT. An admin
      save losing the race answers 409 `course-admin.error.changedMeanwhile`. Tests: deterministic lost-update demo,
      redelivery, 5 students for 2 seats (7 version retries seen). Live: the 5.1b request got its seat on first start;
      two students for the last seat of UI Design Basics → one SeatReserved, one SeatRejected. 45 tests in course-service.
- [x] **5.3** payment-service: simulated payment with a configurable failure rate → `PaymentCompleted` / `PaymentFailed`
      (2026-12-14)
      Port 8084, payment_db, group `payment-service` on `eduflow.course.events` (3 threads, only `SeatReserved`).
      The failure rate lives in `payment_setting` (default 0.20), read on every charge; admins change it through
      `GET/PUT /api/admin/payments/failure-rate`. The gateway call (2 s, `eduflow.payment.delay`) runs outside any
      transaction; the payment row, the `processed_event` mark and the answer in the outbox share one. Declines pick
      `saga.error.paymentDeclined`, `insufficientFunds` or `cardExpired` at random. Live: the two seats reserved in 5.2
      were charged on first start; with the rate at 1, request → PaymentFailed took ~3.2 s across three services.
      13 tests in payment-service.
- [x] **5.4** Completion and compensation: enrollment updates status, course releases the seat when payment fails
      🧠 Saga, compensation
      🗄️ Transaction boundaries inside a Kafka listener (DB commit vs offset commit)
      (2026-12-15)
      enrollment-service (group `enrollment-service`) ends a PENDING enrollment: `PaymentCompleted` → CONFIRMED,
      `SeatRejected` / `PaymentFailed` → CANCELLED with the reason code, and publishes `EnrollmentConfirmed` /
      `EnrollmentCancelled` through the outbox. `SeatReserved` is ignored (stays PENDING). course-service also reads
      the payment topic: `PaymentFailed` marks the reservation RELEASED and gives the seat back (version race retry
      shared with the reservation listener). An unknown or already ended enrollment / seat throws → retry → DLT.
      Live: the new group closed every old dev saga on first start; with the rate at 1 the enrollment was cancelled
      and the seat released in the same millisecond, ~3.9 s after the request; with 0 it was confirmed.
      Tests: course 50, enrollment 19.
- [x] **5.5** End-to-end test of the whole flow with **Testcontainers** (2026-12-16)
      New module `e2e-tests`: Kafka + PostgreSQL in containers, the four service jars as separate JVMs (`-Xmx256m`,
      free ports, logs in `target/e2e-logs`), driven over REST like the frontend. Scenarios: paid → CONFIRMED,
      failed payment → CANCELLED + seat released, full course → seatUnavailable, five students racing for one seat →
      exactly one CONFIRMED. Runs in every `./mvnw verify` (~70 s, mostly the services starting); full build ~3.5 min.
- [x] **5.6** SCR05 My courses (status updates live) (2026-12-16)
      enrollment-service: `GET /api/enrollments/mine` (students, optional `?courseId=`), newest first, with the
      reason as key and text (saga texts copied into its messages). course-service: `GET /api/courses/summaries?ids=`
      (published + unpublished, max 50) for the course names. Frontend: My courses list and, on SCR04, the latest
      enrollment's status in place of the Enroll button ("Enroll again" after a cancellation). Live = polling every 2 s
      while one enrollment is PENDING (user's choice over SSE). Checked in headless Edge: Processing → Cancelled with
      the reason → Enroll again → Enrolled, without reloading. Tests: course 52, enrollment 22, frontend 50.

## Phase 6: notification-service

- [x] **6.1** Send emails via Mailpit on `UserRegistered`, `EnrollmentConfirmed`, `EnrollmentCancelled` (2026-12-17)
      New notification-service (port 8085, notification_db, group `notification-service`). Local copies filled from
      events: `user_contact` (UserRegistered), `course_info` (CoursePublished / CourseUpdated), plus a dev seed copying
      the Flyway-seeded users and courses. Emails are plain-text templates (user's design): `MailTemplate` enum =
      subject + body file in `eduflow.notification.mail.template-location` (`classpath:mail/`), `{0}`, `{1}`...
      replaced as plain text (docs/rules/messages.md section 7). Missing contact / course → retry → DLT.
      Live: the new group's first start replayed the retained history (15 emails); a new sign-up got its welcome
      email ~2.7 s later and its enrollment confirmation ~9 s after sign-up. 17 tests.
- [x] **6.2** In-app notifications + SCR06 (2026-12-17)
      🗄️ Bulk update with `@Modifying` JPQL ("mark all as read") and why it bypasses the persistence context
      `notification` table filled by a third step per event (consumer `notification-inbox`), next to the email step.
      Rows keep the type + arguments (JSONB) + reason code; texts are in messages.properties (`notifications` area)
      and rendered on read. API: `GET /api/notifications` (paged, 20 by default), `/unread-count`,
      `POST /{id}/read` (dirty checking, someone else's id is 404), `POST /read-all` (bulk UPDATE with
      `flushAutomatically` + `clearAutomatically`, shown by `MarkAllReadTest`). Frontend: bell badge polled every
      30 s and after each read action; SCR06 with `Load more` (bigger first page, max 100).
      Live: a new sign-up enrolled in 3 courses got 4 notifications (welcome, 2 confirmed, 1 seat taken).
- [x] **6.3** Live event stream (SSE) + SCR10 Kafka monitor (2026-12-17)
      🧠 Consuming many topics, consumer lag
      notification-service `monitor/`: a listener in its own group (`notification-monitor-<uuid>`, `latest`) reads
      the 4 topics and their DLTs as text, keeps the last 200 in memory and pushes them over SSE
      (`/api/admin/events/stream`; the page reads it with fetch, EventSource cannot send the token).
      `/api/admin/kafka/consumer-lag`: AdminClient, end minus committed offset per group and partition.
      `/api/admin/dlt`: newest 50 per DLT partition, read without a group; replay sends the raw record back once
      (`dlt_replay` table, V3). SCR10 also sets the payment failure rate (payment-service API from 5.3).
      Live: SSE through the Vite proxy; payment-service stopped → lag 1 on its group (state stays STABLE until the
      45 s session timeout); restarted → lag 0. A poison message on `user` went to its DLT; replayed → read error
      again → back on the DLT.

## Phase 7: Administration

- [x] **7.1** SCR07 Dashboard (2026-12-18)
      🗄️ Aggregate queries with native SQL: when to step outside the ORM (the MyBatis way, inside JPA)
      enrollment-service `dashboard/`: a read-only `DashboardRepository` with native SQL on interface projections
      (`COUNT(*) FILTER`, `generate_series`, `AT TIME ZONE`) and one JPQL join to `student_info`, a local copy
      of student names from `UserRegistered` (+ dev seed). Period select TODAY / WEEK / MONTH / ALL; days in the
      browser's time zone. course-service `GET /api/admin/dashboard/courses` (one native query). Chart: Recharts via
      shadcn `chart` (ADR 0002), dashboard route lazy-loaded.
      Live: the first start read every past sign-up into `student_info` (new topic for the group: `earliest`).
- [x] **7.2** SCR09 Enrollment management + event timeline, split in three (each its own branch, merged in order):
  - [x] **7.2a** Event timeline: an `enrollment_event` table (child of `Enrollment`) with one row per saga event
        (Requested, SeatReserved, SeatRejected, PaymentCompleted / Failed, Confirmed / Cancelled), backfilled for
        the enrollments that already exist (2026-12-18)
        🗄️ `@OneToMany` / `@ManyToOne`, cascade and `orphanRemoval`, lazy loading and `LazyInitializationException`
        V4: real foreign key + unique partial index on `event_id`; backfill = Requested at `created_at` and the
        outcome at `updated_at` (`event_id` NULL). `Enrollment.record(envelope)` adds a row, saved by the cascade in
        the transaction of the `processed_event` mark and the outbox row. Ordered by `occurred_at`, then `id`
        (UUID v7). `recorded_at` is a `@CreationTimestamp`. `LazyTimelineTest` shows the lazy collection and
        `LazyInitializationException` outside the transaction (open-in-view is off).
        Live: dev backfill 20 Requested + 10 Confirmed + 10 Cancelled; a new enrollment got its 4 rows.
  - [x] **7.2b** SCR09 view: admin list filtered by status, course and student name or email, server-side paging
        (20 per page), and the timeline of one enrollment (2026-12-18)
        🗄️ `@EntityGraph` vs `JOIN FETCH`, paging a collection fetch, `Specification` / `Page`
        `GET /api/admin/enrollments` (Specification; the student filter is a subquery on `student_info`, names of a
        page in one `findAllById`) and `GET /api/admin/enrollments/{id}` (`@EntityGraph(attributePaths = "events")`:
        one SELECT with a LEFT JOIN). Finding: Hibernate 7.4 no longer pages a `JOIN FETCH` in memory (HHH90003004
        of Hibernate 5/6); it limits the enrollments in a subquery, then joins the events (`FetchTimelineTest`).
        Frontend: table + filters in the URL + timeline dialog (source service, time until recorded, note on
        rebuilt timelines); course titles from course-service. Live: 22 enrollments, 2 pages, both timeline kinds.
  - [x] **7.2c** Manual cancel of a PENDING enrollment by an admin: CANCELLED with reason `cancelledByAdmin`,
        `EnrollmentCancelled` published, course-service releases the seat when it is still reserved; a payment
        result arriving later is recorded in the timeline and ignored (no refund modelled) (2026-12-21)
        🧠 Compensation when a saga is interrupted from outside, late events
        `POST /api/admin/enrollments/{id}/cancel` (409 unless PENDING). Every status change locks the enrollment row
        (`@Lock(PESSIMISTIC_WRITE)`): without it, a payment and an admin at the same moment published two outcomes.
        course-service reads `EnrollmentCancelled` in the same listener as `EnrollmentRequested`; it releases the seat
        by state, whichever of `PaymentFailed` and `EnrollmentCancelled` is read first. V3 there: a cancellation
        without a reservation is remembered, so a request replayed from the DLT later takes no seat.
        Live: payment-service stopped, enrollment stuck, cancelled in SCR09 → seat back; payment-service started →
        the late `PaymentFailed` in the timeline, nothing on the DLT.
- [ ] **7.3** Visual redesign, "the transit map" (design direction left to Claude by the user, 2026-12-22). Every
      course topic is a line with its own color, every enrollment a journey whose stations are the saga steps.
      Signage yellow and aubergine replace white and indigo; still a light theme (Rule 8), no behavior or API change.
      Split in three (each its own branch, merged in order):
  - [x] **7.3a** Foundation, login and sign-up: new palette in `docs/rules/ui-theme.md` and `index.css` with measured
        contrasts, one color token per topic line, a signage typeface for headings, header and sidebar; login and
        sign-up get a full-height yellow panel with a drawn transit map and a train running along it
        (still when the system asks for reduced motion)
        ✅ 2026-12-22: line colors chosen by calculation (blue, teal, magenta, orange stay apart for color-blind readers);
        Barlow for headings; the map is plain SVG and the train a moving dash of the enrollment line, no animation library.
        Below 1024 px the login panel is a band above the form; below 768 px the menu runs across the top.
  - [x] **7.3b** Student screens (SCR03 to SCR06): course cards in the color of their line, course detail, and the
        enrollment shown as a journey (requested, seat, payment, enrolled) that advances while the saga runs
        ✅ 2026-12-22: small backend additions, no contract change: `GET /api/enrollments/mine` also returns the saga
        steps so far, `GET /api/courses/summaries` the topic name (both fetched in the same SELECT). Pages poll every
        second instead of two while an enrollment is PENDING, so each station is seen.
        🗄️ N+1 on a `@OneToMany`: one SELECT per enrollment, avoided with `@EntityGraph`
  - [x] **7.3c** Admin screens (SCR07 to SCR10): dashboard cards and chart, tables, the SCR09 timeline as stations of
        the same line, Kafka monitor; then every screen checked at phone width and by keyboard
        ✅ 2026-12-22: native date input replaced by our own calendar (`react-day-picker`, through shadcn), select boxes
        redrawn, tables become blocks on a phone. Found on the way: the monitor stayed on "Connecting" for up to 20 s,
        because an SSE response sends its headers only with its first byte; the server now sends a comment at once.
        For step 8.1: the dev `enrollment.events.DLT` holds a real dead letter (`No title for course ...`): the course
        "Kafka Streams" is older than the course events, so notification-service never learned its title.

## Phase 8: Advanced

- [x] **8.1** DLT drill: send a broken message on purpose, watch retries, inspect the DLT, replay
      ✅ 2026-12-22: four exercises in `docs/dlt-drill.md`. 1 to 3 were run for real (3 with a wrong mail port instead of
      stopping Mailpit); 4, a real dead letter, is left for the user. Found on the way: retries were logged without
      their reason and dead letters not at all; `FailedDeliveryLogger` in `eduflow-common` now logs both.
- [x] **8.2** Scale consumers: run 2 payment-service instances, observe partition assignment and rebalancing
      🧠 Rebalance, partition assignment
      ✅ 2026-12-22: five experiments in `docs/scaling-drill.md`, all run for real, with `infra/load/enroll-burst.mjs`
      (new students enrolling at once). No service code changed. Two instances help only while there are fewer consumers
      than partitions; one popular course stays on one partition; a crash freezes its partitions for 45 s.
- [ ] **8.3** GitHub Actions CI: build, test, Spotless check
- [ ] **8.4** Enable `obra/superpowers`, let several agents work on several services in parallel, compare with the step-by-step approach
