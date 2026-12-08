# Implementation plan

Each **step** = 1 branch + a few small commits (see the commit rule in `AGENTS.md`).
When a step is done, tick it `[x]` and add the date. This file is the only place where progress is tracked.

Legend: 🧠 = new Kafka concept learned in that step.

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

- [ ] **1.1** `eduflow-common` errors and messages: `MessageKey`, `BusinessException`, `ApiErrorResponse`, global exception handler, `messages-common.properties`, `MessageKeysConsistencyTest`
- [ ] **1.2** `eduflow-contracts`: `EventEnvelope` (eventId, type, version, occurredAt, payload), event records, `EventTopics`
      🧠 Event envelope, schema version, message key
- [ ] **1.3** `eduflow-common` Kafka: JSON serde, retry + DLT, `processed_event` table for idempotent consumers
      🧠 Retry, Dead Letter Topic, idempotent consumer
- [ ] **1.4** `eduflow-common` security: JWT filter, `@CurrentUser`

## Phase 2: user-service

- [ ] **2.1** Service skeleton: Spring Boot, PostgreSQL, Flyway, seed data (1 admin, 3 students)
- [ ] **2.2** Sign-up / login API (issues JWT)
- [ ] **2.3** Publish `UserRegistered`
      🧠 First producer; inspect the message in Kafka UI

## Phase 3: course-service

- [ ] **3.1** Service skeleton + course table + Flyway + seed data
- [ ] **3.2** Admin course API (create, edit, publish, unpublish)
- [ ] **3.3** Student catalog API (search, filter, pagination)
- [ ] **3.4** Publish `CoursePublished` / `CourseUpdated`

## Phase 4: Frontend foundations

- [ ] **4.1** Vite + React + TS + Tailwind + shadcn, light palette, `i18n/messages.ts`
- [ ] **4.2** Layout (header, sidebar), router, JWT storage, role-guarded routes
- [ ] **4.3** SCR01 Login, SCR02 Sign-up
- [ ] **4.4** SCR03 Catalog, SCR04 Course detail
- [ ] **4.5** SCR08 Course management

## Phase 5: Enrollment saga (the Kafka core)

- [ ] **5.1** enrollment-service: create a `PENDING` enrollment + **Outbox** → `EnrollmentRequested`
      🧠 Transactional Outbox
- [ ] **5.2** course-service: consume `EnrollmentRequested` → reserve a seat → `SeatReserved` / `SeatRejected`
      🧠 Consumer, consumer group, optimistic locking when decrementing seats
- [ ] **5.3** payment-service: simulated payment with a configurable failure rate → `PaymentCompleted` / `PaymentFailed`
- [ ] **5.4** Completion and compensation: enrollment updates status, course releases the seat when payment fails
      🧠 Saga, compensation
- [ ] **5.5** End-to-end test of the whole flow with **Testcontainers**
- [ ] **5.6** SCR05 My courses (status updates live)

## Phase 6: notification-service

- [ ] **6.1** Send emails via Mailpit on `UserRegistered`, `EnrollmentConfirmed`, `EnrollmentCancelled`
- [ ] **6.2** In-app notifications + SCR06
- [ ] **6.3** Live event stream (SSE) + SCR10 Kafka monitor
      🧠 Consuming many topics, consumer lag

## Phase 7: Administration

- [ ] **7.1** SCR07 Dashboard
- [ ] **7.2** SCR09 Enrollment management + event timeline

## Phase 8: Advanced

- [ ] **8.1** DLT drill: send a broken message on purpose, watch retries, inspect the DLT, replay
- [ ] **8.2** Scale consumers: run 2 payment-service instances, observe partition assignment and rebalancing
      🧠 Rebalance, partition assignment
- [ ] **8.3** GitHub Actions CI: build, test, Spotless check
- [ ] **8.4** Enable `obra/superpowers`, let several agents work on several services in parallel, compare with the step-by-step approach
